package com.moema.tessel.attendance;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.moema.tessel.audit.AuditLog;
import com.moema.tessel.common.ApiException;
import com.moema.tessel.security.TesselUserDetails;
import com.moema.tessel.user.Role;
import com.moema.tessel.user.Team;
import com.moema.tessel.user.TeamRepository;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/** Clocking in and out, and the gaps between the rota and what really happened. */
@Service
public class AttendanceService {

    /** Up to this late (or early leaving) counts as on time. */
    static final Duration GRACE = Duration.ofMinutes(5);
    /** You may clock in this long before your shift starts. */
    static final Duration EARLY_CLOCK_IN = Duration.ofHours(2);
    /** How far back we look for shifts nobody clocked in for. */
    static final Duration MISSED_LOOKBACK = Duration.ofDays(7);

    private final ShiftRepository shifts;
    private final PunchRepository punches;
    private final GapRepository gaps;
    private final GapFileRepository gapFiles;
    private final SiteRepository sites;
    private final TeamRepository teams;
    private final UserRepository users;
    private final AuditLog auditLog;
    private final Clock clock;
    private final boolean requireLocation;

    public AttendanceService(ShiftRepository shifts,
                             PunchRepository punches,
                             GapRepository gaps,
                             GapFileRepository gapFiles,
                             SiteRepository sites,
                             TeamRepository teams,
                             UserRepository users,
                             AuditLog auditLog,
                             Clock clock,
                             @Value("${tessel.attendance.require-location:false}") boolean requireLocation) {
        this.shifts = shifts;
        this.punches = punches;
        this.gaps = gaps;
        this.gapFiles = gapFiles;
        this.sites = sites;
        this.teams = teams;
        this.users = users;
        this.auditLog = auditLog;
        this.clock = clock;
        this.requireLocation = requireLocation;
    }

    public Instant now() {
        return Instant.now(clock);
    }

    /** The time zone shifts are shown in, for a user's team (e.g. "Europe/Berlin"). */
    @Transactional(readOnly = true)
    public String timeZoneFor(TesselUserDetails user) {
        return siteFor(user.getTeamId()).getTimeZone();
    }

    // ---------------------------------------------------------------- clocking

    @Transactional
    public ClockResult clockIn(TesselUserDetails me, Double latitude, Double longitude) {
        Instant now = now();
        if (isClockedIn(me.getId())) {
            throw ApiException.conflict("You're already clocked in");
        }
        Boolean locationOk = checkLocation(siteFor(me.getTeamId()), latitude, longitude);
        Shift shift = shifts.findOpen(me.getId(), now.plus(EARLY_CLOCK_IN), now).stream().findFirst().orElse(null);

        Punch punch = punches.save(new Punch(me.getId(), shift == null ? null : shift.getId(),
                PunchType.IN, now, latitude, longitude, locationOk));
        auditLog.record(me.getId(), "CLOCK_IN", "punch", punch.getId(), locationDetails(locationOk));

        Gap gap = null;
        if (shift != null) {
            Duration late = Duration.between(shift.getStartAt(), now);
            if (late.compareTo(GRACE) > 0) {
                gap = openGap(shift, GapType.LATE, late.toMinutes(), now);
            }
        }
        return new ClockResult(punch, shift, gap);
    }

    @Transactional
    public ClockResult clockOut(TesselUserDetails me, Double latitude, Double longitude) {
        Instant now = now();
        Punch clockIn = punches.findFirstByUserIdOrderByPunchedAtDesc(me.getId())
                .filter(p -> p.getType() == PunchType.IN)
                .orElseThrow(() -> ApiException.conflict("You're not clocked in"));
        Boolean locationOk = checkLocation(siteFor(me.getTeamId()), latitude, longitude);
        Shift shift = clockIn.getShiftId() == null ? null : shifts.findById(clockIn.getShiftId()).orElse(null);

        Punch punch = punches.save(new Punch(me.getId(), clockIn.getShiftId(),
                PunchType.OUT, now, latitude, longitude, locationOk));
        auditLog.record(me.getId(), "CLOCK_OUT", "punch", punch.getId(), locationDetails(locationOk));

        Gap gap = null;
        if (shift != null) {
            Duration early = Duration.between(now, shift.getEndAt());
            if (early.compareTo(GRACE) > 0) {
                gap = openGap(shift, GapType.EARLY_LEAVE, early.toMinutes(), now);
            }
        }
        return new ClockResult(punch, shift, gap);
    }

    /** Creates a MISSED gap for every recent shift that ended without a clock-in. Safe to run any time. */
    @Transactional
    public int detectMissedShifts() {
        Instant now = now();
        List<Shift> missed = shifts.findMissed(now, now.minus(MISSED_LOOKBACK));
        for (Shift shift : missed) {
            openGap(shift, GapType.MISSED, shift.lengthMinutes(), now);
        }
        return missed.size();
    }

    // ---------------------------------------------------------------- employee view

    @Transactional
    public EmployeeAttendance employeeView(TesselUserDetails me) {
        detectMissedShifts();
        Instant now = now();
        Site site = siteFor(me.getTeamId());
        Punch last = punches.findFirstByUserIdOrderByPunchedAtDesc(me.getId()).orElse(null);
        boolean clockedIn = last != null && last.getType() == PunchType.IN;
        Shift current = shifts.findOpen(me.getId(), now, now).stream().findFirst().orElse(null);
        Shift next = shifts.findFirstByUserIdAndStartAtAfterOrderByStartAtAsc(me.getId(), now).orElse(null);
        List<Punch> recent = punches.findByUserIdAndPunchedAtAfterOrderByPunchedAtDesc(
                me.getId(), now.minus(Duration.ofDays(1)));
        List<Gap> myGaps = gaps.findByUserIdAndCreatedAtAfterOrderByCreatedAtDesc(
                me.getId(), now.minus(Duration.ofDays(30)));
        return new EmployeeAttendance(site, clockedIn, clockedIn ? last : null, current, next, recent,
                myGaps, shiftsOf(myGaps));
    }

    /** The employee explains a gap, optionally with a file (doctor's note, train delay screenshot...). */
    @Transactional
    public Gap justify(TesselUserDetails me, Long gapId, String reason, MultipartFile file) {
        Gap gap = gaps.findById(gapId)
                .filter(g -> g.getUserId().equals(me.getId()))
                .orElseThrow(() -> ApiException.notFound("Issue not found"));
        if (gap.getStatus() != GapStatus.OPEN) {
            throw ApiException.conflict("This issue was already explained");
        }
        String cleanReason = clean(reason);
        if (cleanReason == null) {
            throw ApiException.badRequest("Explain what happened");
        }
        if (cleanReason.length() > 500) {
            throw ApiException.badRequest("Keep the explanation under 500 characters");
        }

        if (file != null && !file.isEmpty()) {
            byte[] data = readBytes(file);
            String contentType = UploadRules.checkedContentType(data);
            gap.attachFile(UploadRules.safeFileName(file.getOriginalFilename()), contentType);
            gapFiles.save(new GapFile(gap.getId(), data));
        }
        gap.justify(cleanReason, now());

        Map<String, Object> details = new HashMap<>();
        details.put("type", gap.getType().name());
        details.put("withFile", gap.hasFile());
        auditLog.record(me.getId(), "GAP_JUSTIFIED", "gap", gap.getId(), details);
        return gap;
    }

    @Transactional(readOnly = true)
    public FileDownload fileForEmployee(TesselUserDetails me, Long gapId) {
        Gap gap = gaps.findById(gapId)
                .filter(g -> g.getUserId().equals(me.getId()))
                .orElseThrow(() -> ApiException.notFound("File not found"));
        return fileOf(gap);
    }

    // ---------------------------------------------------------------- manager view

    /** Who is in, late or out right now, for the manager's own team. */
    @Transactional
    public List<MemberStatus> teamNow(TesselUserDetails manager) {
        detectMissedShifts();
        Instant now = now();
        List<MemberStatus> result = new ArrayList<>();
        for (User member : users.findByTeamIdAndRoleOrderByFullNameAsc(manager.getTeamId(), Role.EMPLOYEE)) {
            if (!member.isActive()) {
                continue;
            }
            Punch last = punches.findFirstByUserIdOrderByPunchedAtDesc(member.getId()).orElse(null);
            Shift current = shifts.findOpen(member.getId(), now, now).stream().findFirst().orElse(null);
            boolean in = last != null && last.getType() == PunchType.IN;

            MemberStatus.State state;
            long lateMinutes = 0;
            if (in) {
                state = MemberStatus.State.IN;
            } else if (current != null && Duration.between(current.getStartAt(), now).compareTo(GRACE) > 0) {
                state = MemberStatus.State.LATE;
                lateMinutes = Duration.between(current.getStartAt(), now).toMinutes();
            } else {
                state = MemberStatus.State.OUT;
            }
            result.add(new MemberStatus(member.getId(), member.getFullName(), state,
                    in ? last.getPunchedAt() : null, current, lateMinutes));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<TeamGap> gapsToReview(TesselUserDetails manager) {
        List<Gap> waiting = gaps.findJustifiedForTeam(manager.getTeamId());
        Map<Long, Shift> shiftsById = shiftsOf(waiting);
        Map<Long, String> names = new HashMap<>();
        users.findAllById(waiting.stream().map(Gap::getUserId).distinct().toList())
                .forEach(u -> names.put(u.getId(), u.getFullName()));
        return waiting.stream()
                .map(g -> new TeamGap(g, names.getOrDefault(g.getUserId(), "Unknown"), shiftsById.get(g.getShiftId())))
                .toList();
    }

    @Transactional
    public Gap review(TesselUserDetails manager, Long gapId, boolean accept, String reason) {
        Gap gap = teamGap(manager, gapId);
        if (gap.getStatus() != GapStatus.JUSTIFIED) {
            throw ApiException.conflict(gap.getStatus() == GapStatus.OPEN
                    ? "This issue hasn't been explained yet"
                    : "This explanation was already reviewed");
        }
        String cleanReason = clean(reason);
        if (!accept && cleanReason == null) {
            throw ApiException.badRequest("Give a reason when you reject an explanation");
        }
        gap.review(accept, manager.getId(), cleanReason, now());

        Map<String, Object> details = new HashMap<>();
        details.put("employeeId", gap.getUserId());
        if (cleanReason != null) {
            details.put("reason", cleanReason);
        }
        auditLog.record(manager.getId(), accept ? "GAP_ACCEPTED" : "GAP_REJECTED", "gap", gap.getId(), details);
        return gap;
    }

    @Transactional(readOnly = true)
    public FileDownload fileForManager(TesselUserDetails manager, Long gapId) {
        return fileOf(teamGap(manager, gapId));
    }

    // ---------------------------------------------------------------- helpers

    private boolean isClockedIn(Long userId) {
        return punches.findFirstByUserIdOrderByPunchedAtDesc(userId)
                .map(p -> p.getType() == PunchType.IN)
                .orElse(false);
    }

    private Gap openGap(Shift shift, GapType type, long minutes, Instant now) {
        if (gaps.existsByShiftIdAndType(shift.getId(), type)) {
            return null; // already recorded, e.g. clocking in late twice for the same shift
        }
        Gap gap = gaps.save(new Gap(shift.getUserId(), shift.getId(), type, (int) minutes, now));
        auditLog.record(null, "GAP_CREATED", "gap", gap.getId(), Map.of("type", type.name(), "minutes", minutes));
        return gap;
    }

    /**
     * true/false = inside/outside the site circle, null = no location sent.
     * With require-location on, missing or outside locations are refused.
     */
    Boolean checkLocation(Site site, Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            if (requireLocation) {
                throw ApiException.badRequest("Turn on location to clock in");
            }
            return null;
        }
        if (!GeoDistance.isValid(latitude, longitude)) {
            throw ApiException.badRequest("That location isn't valid");
        }
        double meters = GeoDistance.meters(site.getLatitude(), site.getLongitude(), latitude, longitude);
        boolean inside = meters <= site.getRadiusMeters();
        if (!inside && requireLocation) {
            throw ApiException.badRequest("You're " + Math.round(meters) + " m from " + site.getName()
                    + ". Clock in when you're at work.");
        }
        return inside;
    }

    private Site siteFor(Long teamId) {
        Long siteId = teams.findById(teamId).map(Team::getSiteId)
                .orElseThrow(() -> new IllegalStateException("Team " + teamId + " has no site"));
        return sites.findById(siteId)
                .orElseThrow(() -> new IllegalStateException("Site " + siteId + " not found"));
    }

    /** A gap from the manager's own team; another team's gap answers 404 so nothing leaks. */
    private Gap teamGap(TesselUserDetails manager, Long gapId) {
        Gap gap = gaps.findById(gapId).orElseThrow(() -> ApiException.notFound("Issue not found"));
        boolean sameTeam = users.findById(gap.getUserId())
                .map(u -> u.getTeamId().equals(manager.getTeamId()))
                .orElse(false);
        if (!sameTeam) {
            throw ApiException.notFound("Issue not found");
        }
        return gap;
    }

    private FileDownload fileOf(Gap gap) {
        if (!gap.hasFile()) {
            throw ApiException.notFound("File not found");
        }
        GapFile file = gapFiles.findById(gap.getId()).orElseThrow(() -> ApiException.notFound("File not found"));
        return new FileDownload(gap.getFileName(), gap.getFileType(), file.getData());
    }

    private Map<Long, Shift> shiftsOf(List<Gap> list) {
        Map<Long, Shift> byId = new HashMap<>();
        shifts.findAllById(list.stream().map(Gap::getShiftId).distinct().toList())
                .forEach(s -> byId.put(s.getId(), s));
        return byId;
    }

    private static Map<String, Object> locationDetails(Boolean locationOk) {
        Map<String, Object> details = new HashMap<>();
        details.put("locationOk", locationOk);
        return details;
    }

    private static byte[] readBytes(MultipartFile file) {
        if (file.getSize() > UploadRules.MAX_BYTES) {
            throw ApiException.badRequest("The file is larger than 2 MB");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw ApiException.badRequest("Couldn't read the file. Try again.");
        }
    }

    private static String clean(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.strip();
    }

    // ---------------------------------------------------------------- result types

    public record ClockResult(Punch punch, Shift shift, Gap gap) {
    }

    public record EmployeeAttendance(Site site, boolean clockedIn, Punch clockedInSince, Shift currentShift,
                                     Shift nextShift, List<Punch> recentPunches, List<Gap> gaps,
                                     Map<Long, Shift> gapShifts) {
    }

    public record MemberStatus(Long userId, String fullName, State state, Instant since, Shift currentShift,
                               long lateMinutes) {
        public enum State { IN, LATE, OUT }
    }

    public record TeamGap(Gap gap, String employeeName, Shift shift) {
    }

    public record FileDownload(String name, String contentType, byte[] data) {
    }
}
