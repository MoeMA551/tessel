package com.moema.tessel.leave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.moema.tessel.audit.AuditLog;
import com.moema.tessel.common.ApiException;
import com.moema.tessel.security.TesselUserDetails;
import com.moema.tessel.user.Role;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/** The time-off rules, tested with a fixed "today" and no database. */
class LeaveServiceTest {

    // "Today" is Tuesday 1 December 2026
    private static final Clock CLOCK = Clock.fixed(
            LocalDate.of(2026, 12, 1).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);

    private LeaveRequestRepository requests;
    private LeaveBalanceRepository balances;
    private HolidayRepository holidays;
    private UserRepository users;
    private AuditLog auditLog;
    private LeaveService service;

    private final TesselUserDetails kenji = new TesselUserDetails(2L, "kenji.sato@example.com", null,
            "Kenji Sato", Role.EMPLOYEE, 1L, "Front Desk", true);
    private final TesselUserDetails aiko = new TesselUserDetails(1L, "aiko.tanaka@example.com", null,
            "Aiko Tanaka", Role.MANAGER, 1L, "Front Desk", true);
    private final TesselUserDetails daniel = new TesselUserDetails(8L, "daniel.okafor@example.com", null,
            "Daniel Okafor", Role.MANAGER, 2L, "Housekeeping", true);

    @BeforeEach
    void setUp() {
        requests = mock(LeaveRequestRepository.class);
        balances = mock(LeaveBalanceRepository.class);
        holidays = mock(HolidayRepository.class);
        users = mock(UserRepository.class);
        auditLog = mock(AuditLog.class);
        service = new LeaveService(requests, balances, holidays, users, auditLog, CLOCK, 25);

        // defaults: 25 days, no holidays, nothing booked, saving returns what it was given
        when(balances.findByUserIdAndLeaveYear(anyLong(), eq(2026)))
                .thenReturn(Optional.of(new LeaveBalance(2L, 2026, 25)));
        when(holidays.findByHolidayDateBetween(any(), any())).thenReturn(List.of());
        when(requests.findByUserIdAndTypeAndStatusInAndStartDateBetween(anyLong(), any(), anyCollection(), any(), any()))
                .thenReturn(List.of());
        when(requests.countOverlapping(anyLong(), anyCollection(), any(), any())).thenReturn(0L);
        when(requests.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(users.findById(2L)).thenReturn(Optional.of(
                new User("kenji.sato@example.com", "x", "Kenji Sato", Role.EMPLOYEE, 1L)));
    }

    // ---- balance maths ----

    @Test
    void balanceSplitsTakenBookedAndPending() {
        LeaveRequest past = approved(new LeaveRequest(2L, LeaveType.VACATION,
                LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 3), 2, null));
        LeaveRequest future = approved(new LeaveRequest(2L, LeaveType.VACATION,
                MONDAY, MONDAY.plusDays(2), 3, null));
        LeaveRequest waiting = new LeaveRequest(2L, LeaveType.VACATION,
                MONDAY.plusDays(7), MONDAY.plusDays(7), 1, null);
        when(requests.findByUserIdAndTypeAndStatusInAndStartDateBetween(eq(2L), eq(LeaveType.VACATION),
                anyCollection(), any(), any())).thenReturn(List.of(past, future, waiting));

        BalanceSummary balance = service.balance(2L, 2026);

        assertThat(balance.total()).isEqualTo(25);
        assertThat(balance.taken()).isEqualTo(2);
        assertThat(balance.booked()).isEqualTo(3);
        assertThat(balance.pending()).isEqualTo(1);
        assertThat(balance.available()).isEqualTo(19);
    }

    @Test
    void firstBalanceOfTheYearGetsTheDefaultAllowance() {
        when(balances.findByUserIdAndLeaveYear(2L, 2027)).thenReturn(Optional.empty());
        when(balances.save(any(LeaveBalance.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.balance(2L, 2027).total()).isEqualTo(25);
        verify(balances).save(any(LeaveBalance.class));
    }

    // ---- creating a request ----

    @Test
    void createCountsWorkingDaysWithoutHolidays() {
        // Monday to Friday, with a holiday on Wednesday = 4 days
        when(holidays.findByHolidayDateBetween(MONDAY, MONDAY.plusDays(4)))
                .thenReturn(List.of(new Holiday(MONDAY.plusDays(2), "Test holiday")));

        LeaveRequest created = service.create(kenji, LeaveType.VACATION, MONDAY, MONDAY.plusDays(4), "  Family trip  ");

        assertThat(created.getDays()).isEqualTo(4);
        assertThat(created.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(created.getNote()).isEqualTo("Family trip");
        verify(auditLog).record(eq(2L), eq("LEAVE_REQUESTED"), eq("leave_request"), any(), anyMap());
    }

    @Test
    void createRejectsMoreDaysThanAvailable() {
        when(balances.findByUserIdAndLeaveYear(2L, 2026)).thenReturn(Optional.of(new LeaveBalance(2L, 2026, 2)));

        assertThatThrownBy(() -> service.create(kenji, LeaveType.VACATION, MONDAY, MONDAY.plusDays(2), null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("this needs 3 and you have 2 left");
        verify(requests, never()).save(any());
    }

    @Test
    void unpaidLeaveDoesNotNeedBalance() {
        when(balances.findByUserIdAndLeaveYear(2L, 2026)).thenReturn(Optional.of(new LeaveBalance(2L, 2026, 0)));

        LeaveRequest created = service.create(kenji, LeaveType.UNPAID, MONDAY, MONDAY.plusDays(2), null);

        assertThat(created.getDays()).isEqualTo(3);
    }

    @Test
    void createRejectsDatesInThePast() {
        assertThatThrownBy(() -> service.create(kenji, LeaveType.VACATION,
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 30), null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("past");
    }

    @Test
    void createRejectsOverlappingRequests() {
        when(requests.countOverlapping(eq(2L), anyCollection(), any(), any())).thenReturn(1L);

        assertThatThrownBy(() -> service.create(kenji, LeaveType.VACATION, MONDAY, MONDAY, null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already have time off");
    }

    @Test
    void createRejectsWeekendOnlyRequests() {
        LocalDate saturday = MONDAY.minusDays(2);
        assertThatThrownBy(() -> service.create(kenji, LeaveType.VACATION, saturday, saturday.plusDays(1), null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("weekends or public holidays");
    }

    // ---- deciding ----

    @Test
    void teamManagerCanApprove() {
        LeaveRequest request = new LeaveRequest(2L, LeaveType.VACATION, MONDAY, MONDAY, 1, null);
        when(requests.findById(10L)).thenReturn(Optional.of(request));

        LeaveRequest decided = service.decide(aiko, 10L, true, null);

        assertThat(decided.getStatus()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(decided.getDecidedBy()).isEqualTo(1L);
        verify(auditLog).record(eq(1L), eq("LEAVE_APPROVED"), anyString(), any(), anyMap());
    }

    @Test
    void managerOfAnotherTeamGetsNotFound() {
        LeaveRequest request = new LeaveRequest(2L, LeaveType.VACATION, MONDAY, MONDAY, 1, null);
        when(requests.findById(10L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.decide(daniel, 10L, true, null))
                .isInstanceOf(ApiException.class)
                .hasMessage("Request not found");
        assertThat(request.getStatus()).isEqualTo(LeaveStatus.PENDING);
    }

    @Test
    void denyNeedsAReason() {
        LeaveRequest request = new LeaveRequest(2L, LeaveType.VACATION, MONDAY, MONDAY, 1, null);
        when(requests.findById(10L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.decide(aiko, 10L, false, "   "))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("reason");
    }

    @Test
    void cannotDecideTwice() {
        LeaveRequest request = approved(new LeaveRequest(2L, LeaveType.VACATION, MONDAY, MONDAY, 1, null));
        when(requests.findById(10L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.decide(aiko, 10L, false, "Too busy"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already approved");
    }

    private static LeaveRequest approved(LeaveRequest request) {
        request.approve(1L, null, CLOCK.instant());
        return request;
    }
}
