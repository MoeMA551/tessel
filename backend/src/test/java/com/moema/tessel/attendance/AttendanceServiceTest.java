package com.moema.tessel.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.moema.tessel.audit.AuditLog;
import com.moema.tessel.common.ApiException;
import com.moema.tessel.security.TesselUserDetails;
import com.moema.tessel.user.Role;
import com.moema.tessel.user.Team;
import com.moema.tessel.user.TeamRepository;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/** Clock-in rules with a fixed "now" (Monday 7 Dec 2026, 10:00 UTC) and no database. */
class AttendanceServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    // The demo site in Berlin, and a point 2.5 km away
    private static final Site SITE = new Site("Harbor Hostel Berlin", 52.5065, 13.4416, 150, "Europe/Berlin");
    private static final double FAR_LAT = 52.5163;
    private static final double FAR_LNG = 13.3777;

    private ShiftRepository shifts;
    private PunchRepository punches;
    private GapRepository gaps;
    private GapFileRepository gapFiles;
    private UserRepository users;
    private AuditLog auditLog;
    private AttendanceService service;

    private final TesselUserDetails kenji = new TesselUserDetails(2L, "kenji.sato@example.com", null,
            "Kenji Sato", Role.EMPLOYEE, 1L, "Front Desk", true);
    private final TesselUserDetails aiko = new TesselUserDetails(1L, "aiko.tanaka@example.com", null,
            "Aiko Tanaka", Role.MANAGER, 1L, "Front Desk", true);
    private final TesselUserDetails daniel = new TesselUserDetails(8L, "daniel.okafor@example.com", null,
            "Daniel Okafor", Role.MANAGER, 2L, "Housekeeping", true);

    @BeforeEach
    void setUp() {
        shifts = mock(ShiftRepository.class);
        punches = mock(PunchRepository.class);
        gaps = mock(GapRepository.class);
        gapFiles = mock(GapFileRepository.class);
        users = mock(UserRepository.class);
        auditLog = mock(AuditLog.class);
        service = build(false);

        when(punches.findFirstByUserIdOrderByPunchedAtDesc(any())).thenReturn(Optional.empty());
        when(punches.save(any(Punch.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(gaps.save(any(Gap.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(shifts.findOpen(any(), any(), any())).thenReturn(List.of());
        when(users.findById(2L)).thenReturn(Optional.of(
                new User("kenji.sato@example.com", "x", "Kenji Sato", Role.EMPLOYEE, 1L)));
    }

    private AttendanceService build(boolean requireLocation) {
        Team team = mock(Team.class);
        when(team.getSiteId()).thenReturn(1L);
        TeamRepository teams = mock(TeamRepository.class);
        when(teams.findById(any())).thenReturn(Optional.of(team));
        SiteRepository sites = mock(SiteRepository.class);
        when(sites.findById(any())).thenReturn(Optional.of(SITE));
        return new AttendanceService(shifts, punches, gaps, gapFiles, sites, teams, users, auditLog, CLOCK,
                requireLocation);
    }

    private static Shift shiftStartingAt(Instant start) {
        return new Shift(2L, 1L, start, start.plus(Duration.ofHours(8)));
    }

    // ---- clock in ----

    @Test
    void clockingInTwentyMinutesLateOpensALateGap() {
        when(shifts.findOpen(eq(2L), any(), any())).thenReturn(List.of(shiftStartingAt(NOW.minusSeconds(20 * 60))));

        AttendanceService.ClockResult result = service.clockIn(kenji, null, null);

        assertThat(result.punch().getType()).isEqualTo(PunchType.IN);
        assertThat(result.gap()).isNotNull();
        assertThat(result.gap().getType()).isEqualTo(GapType.LATE);
        assertThat(result.gap().getMinutes()).isEqualTo(20);
        assertThat(result.gap().getStatus()).isEqualTo(GapStatus.OPEN);
    }

    @Test
    void clockingInWithinFiveMinutesIsOnTime() {
        when(shifts.findOpen(eq(2L), any(), any())).thenReturn(List.of(shiftStartingAt(NOW.minusSeconds(3 * 60))));

        assertThat(service.clockIn(kenji, null, null).gap()).isNull();
    }

    @Test
    void clockingInBeforeTheShiftIsOnTime() {
        when(shifts.findOpen(eq(2L), any(), any())).thenReturn(List.of(shiftStartingAt(NOW.plusSeconds(3600))));

        assertThat(service.clockIn(kenji, null, null).gap()).isNull();
    }

    @Test
    void cannotClockInTwice() {
        when(punches.findFirstByUserIdOrderByPunchedAtDesc(2L)).thenReturn(Optional.of(
                new Punch(2L, null, PunchType.IN, NOW.minusSeconds(600), null, null, null)));

        assertThatThrownBy(() -> service.clockIn(kenji, null, null))
                .isInstanceOf(ApiException.class)
                .hasMessage("You're already clocked in");
    }

    // ---- clock out ----

    @Test
    void clockingOutThirtyMinutesEarlyOpensAnEarlyLeaveGap() {
        Shift shift = new Shift(2L, 1L, NOW.minus(Duration.ofHours(8)), NOW.plusSeconds(30 * 60));
        when(punches.findFirstByUserIdOrderByPunchedAtDesc(2L)).thenReturn(Optional.of(
                new Punch(2L, 5L, PunchType.IN, NOW.minus(Duration.ofHours(8)), null, null, null)));
        when(shifts.findById(5L)).thenReturn(Optional.of(shift));

        AttendanceService.ClockResult result = service.clockOut(kenji, null, null);

        assertThat(result.punch().getType()).isEqualTo(PunchType.OUT);
        assertThat(result.gap().getType()).isEqualTo(GapType.EARLY_LEAVE);
        assertThat(result.gap().getMinutes()).isEqualTo(30);
    }

    @Test
    void cannotClockOutWithoutClockingIn() {
        assertThatThrownBy(() -> service.clockOut(kenji, null, null))
                .isInstanceOf(ApiException.class)
                .hasMessage("You're not clocked in");
    }

    // ---- location ----

    @Test
    void locationInsideTheCircleIsOk() {
        assertThat(service.checkLocation(SITE, 52.5066, 13.4417)).isTrue();
    }

    @Test
    void locationOutsideIsRecordedButAllowedInDemoMode() {
        assertThat(service.checkLocation(SITE, FAR_LAT, FAR_LNG)).isFalse();
        assertThat(service.checkLocation(SITE, null, null)).isNull();
    }

    @Test
    void locationOutsideIsRefusedWhenRequired() {
        AttendanceService strict = build(true);

        assertThatThrownBy(() -> strict.clockIn(kenji, FAR_LAT, FAR_LNG))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("m from Harbor Hostel Berlin");
        assertThatThrownBy(() -> strict.clockIn(kenji, null, null))
                .hasMessage("Turn on location to clock in");
    }

    // ---- missed shifts ----

    @Test
    void shiftsWithNoClockInBecomeMissedGaps() {
        Shift missed = new Shift(2L, 1L, NOW.minus(Duration.ofHours(10)), NOW.minus(Duration.ofHours(2)));
        when(shifts.findMissed(eq(NOW), any())).thenReturn(List.of(missed));

        assertThat(service.detectMissedShifts()).isEqualTo(1);
        verify(gaps).save(any(Gap.class));
    }

    // ---- explaining ----

    @Test
    void explainingNeedsAReason() {
        when(gaps.findById(10L)).thenReturn(Optional.of(new Gap(2L, 5L, GapType.LATE, 20, NOW)));

        assertThatThrownBy(() -> service.justify(kenji, 10L, "  ", null))
                .isInstanceOf(ApiException.class)
                .hasMessage("Explain what happened");
    }

    @Test
    void explainingSomeoneElsesGapIsNotFound() {
        when(gaps.findById(10L)).thenReturn(Optional.of(new Gap(3L, 5L, GapType.LATE, 20, NOW)));

        assertThatThrownBy(() -> service.justify(kenji, 10L, "Train", null))
                .isInstanceOf(ApiException.class)
                .hasMessage("Issue not found");
    }

    @Test
    void explanationWithAPdfIsSaved() {
        Gap gap = new Gap(2L, 5L, GapType.LATE, 20, NOW);
        when(gaps.findById(10L)).thenReturn(Optional.of(gap));
        MockMultipartFile pdf = new MockMultipartFile("file", "delay.pdf", "application/pdf",
                "%PDF-1.4 train delay".getBytes());

        service.justify(kenji, 10L, " Train was cancelled ", pdf);

        assertThat(gap.getStatus()).isEqualTo(GapStatus.JUSTIFIED);
        assertThat(gap.getReason()).isEqualTo("Train was cancelled");
        assertThat(gap.getFileName()).isEqualTo("delay.pdf");
        assertThat(gap.getFileType()).isEqualTo("application/pdf");
        verify(gapFiles).save(any(GapFile.class));
    }

    // ---- manager review ----

    @Test
    void managerOfAnotherTeamCannotReview() {
        Gap gap = new Gap(2L, 5L, GapType.LATE, 20, NOW);
        gap.justify("Train", NOW);
        when(gaps.findById(10L)).thenReturn(Optional.of(gap));

        assertThatThrownBy(() -> service.review(daniel, 10L, true, null))
                .isInstanceOf(ApiException.class)
                .hasMessage("Issue not found");
    }

    @Test
    void rejectingNeedsAReason() {
        Gap gap = new Gap(2L, 5L, GapType.LATE, 20, NOW);
        gap.justify("Train", NOW);
        when(gaps.findById(10L)).thenReturn(Optional.of(gap));

        assertThatThrownBy(() -> service.review(aiko, 10L, false, null))
                .hasMessage("Give a reason when you reject an explanation");
    }

    @Test
    void cannotReviewBeforeTheEmployeeExplains() {
        when(gaps.findById(10L)).thenReturn(Optional.of(new Gap(2L, 5L, GapType.LATE, 20, NOW)));

        assertThatThrownBy(() -> service.review(aiko, 10L, true, null))
                .hasMessage("This issue hasn't been explained yet");
    }

    @Test
    void teamManagerAcceptsAnExplanation() {
        Gap gap = new Gap(2L, 5L, GapType.LATE, 20, NOW);
        gap.justify("Train", NOW);
        when(gaps.findById(10L)).thenReturn(Optional.of(gap));

        service.review(aiko, 10L, true, null);

        assertThat(gap.getStatus()).isEqualTo(GapStatus.ACCEPTED);
        assertThat(gap.getReviewedBy()).isEqualTo(1L);
    }
}
