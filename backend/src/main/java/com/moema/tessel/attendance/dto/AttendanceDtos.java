package com.moema.tessel.attendance.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.moema.tessel.attendance.AttendanceService.MemberStatus;
import com.moema.tessel.attendance.AttendanceService.TeamGap;
import com.moema.tessel.attendance.Gap;
import com.moema.tessel.attendance.Punch;
import com.moema.tessel.attendance.Shift;

import jakarta.validation.constraints.Size;

/**
 * What the attendance endpoints send and receive.
 * Times are exact moments (ISO-8601, UTC). timeZone says how to show them (the site's local time).
 */
public final class AttendanceDtos {

    private AttendanceDtos() {
    }

    /** Body of clock-in and clock-out. Both fields are optional (location may be off). */
    public record ClockInput(Double latitude, Double longitude) {
    }

    public record ReviewInput(@Size(max = 500, message = "must be 500 characters or fewer") String reason) {
    }

    public record ShiftResponse(Long id, Instant startAt, Instant endAt) {

        public static ShiftResponse from(Shift shift) {
            return shift == null ? null : new ShiftResponse(shift.getId(), shift.getStartAt(), shift.getEndAt());
        }
    }

    public record PunchResponse(Long id, String type, Instant punchedAt, Boolean locationOk) {

        public static PunchResponse from(Punch punch) {
            return punch == null ? null
                    : new PunchResponse(punch.getId(), punch.getType().name(), punch.getPunchedAt(), punch.getLocationOk());
        }
    }

    public record GapResponse(
            Long id,
            String type,
            int minutes,
            String status,
            Instant createdAt,
            ShiftResponse shift,
            String reason,
            String fileName,
            String reviewReason) {

        public static GapResponse from(Gap gap, Shift shift) {
            return gap == null ? null
                    : new GapResponse(gap.getId(), gap.getType().name(), gap.getMinutes(), gap.getStatus().name(),
                            gap.getCreatedAt(), ShiftResponse.from(shift), gap.getReason(), gap.getFileName(),
                            gap.getReviewReason());
        }

        public static List<GapResponse> list(List<Gap> gaps, Map<Long, Shift> shiftsById) {
            return gaps.stream().map(g -> from(g, shiftsById.get(g.getShiftId()))).toList();
        }
    }

    public record EmployeeAttendanceResponse(
            String siteName,
            String timeZone,
            boolean clockedIn,
            Instant clockedInSince,
            ShiftResponse currentShift,
            ShiftResponse nextShift,
            List<PunchResponse> recentPunches,
            List<GapResponse> gaps) {
    }

    /** After clocking in or out. gap is set when it created a late / early-leave issue. */
    public record ClockResponse(boolean clockedIn, PunchResponse punch, ShiftResponse shift, GapResponse gap) {
    }

    public record MemberStatusResponse(
            Long userId,
            String fullName,
            String state,
            Instant since,
            ShiftResponse currentShift,
            long lateMinutes) {

        public static MemberStatusResponse from(MemberStatus m) {
            return new MemberStatusResponse(m.userId(), m.fullName(), m.state().name(), m.since(),
                    ShiftResponse.from(m.currentShift()), m.lateMinutes());
        }
    }

    public record TeamNowResponse(String timeZone, List<MemberStatusResponse> members) {
    }

    public record TeamGapResponse(
            Long id,
            Long employeeId,
            String employeeName,
            String type,
            int minutes,
            String status,
            ShiftResponse shift,
            String reason,
            String fileName,
            Instant justifiedAt) {

        public static TeamGapResponse from(TeamGap t) {
            Gap g = t.gap();
            return new TeamGapResponse(g.getId(), g.getUserId(), t.employeeName(), g.getType().name(),
                    g.getMinutes(), g.getStatus().name(), ShiftResponse.from(t.shift()), g.getReason(),
                    g.getFileName(), g.getJustifiedAt());
        }
    }

    public record GapsToReviewResponse(String timeZone, List<TeamGapResponse> gaps) {
    }
}
