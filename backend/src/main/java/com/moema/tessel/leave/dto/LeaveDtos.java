package com.moema.tessel.leave.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.moema.tessel.leave.BalanceSummary;
import com.moema.tessel.leave.LeaveRequest;
import com.moema.tessel.leave.LeaveType;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What the leave endpoints send and receive. */
public final class LeaveDtos {

    private LeaveDtos() {
    }

    /** Body of POST /api/employee/leave-requests. */
    public record CreateLeaveRequestInput(
            @NotNull(message = "is required") LeaveType type,
            @NotNull(message = "is required") LocalDate startDate,
            @NotNull(message = "is required") LocalDate endDate,
            @Size(max = 500, message = "must be 500 characters or fewer") String note) {
    }

    /** Body of POST .../approve and .../deny. A reason is required to deny. */
    public record DecisionInput(@Size(max = 500, message = "must be 500 characters or fewer") String reason) {
    }

    public record DaysResponse(int days) {
    }

    public record BalanceResponse(int year, int total, int taken, int booked, int pending, int available) {

        public static BalanceResponse from(BalanceSummary b) {
            return new BalanceResponse(b.year(), b.total(), b.taken(), b.booked(), b.pending(), b.available());
        }
    }

    public record LeaveRequestResponse(
            Long id,
            String type,
            LocalDate startDate,
            LocalDate endDate,
            int days,
            String note,
            String status,
            String decisionReason,
            Instant decidedAt) {

        public static LeaveRequestResponse from(LeaveRequest r) {
            return new LeaveRequestResponse(r.getId(), r.getType().name(), r.getStartDate(), r.getEndDate(),
                    r.getDays(), r.getNote(), r.getStatus().name(), r.getDecisionReason(), r.getDecidedAt());
        }
    }

    /** GET /api/employee/leave: this year's balance plus every request. */
    public record MyLeaveResponse(BalanceResponse balance, List<LeaveRequestResponse> requests) {
    }

    /** One row in the manager's inbox. availableDays = vacation days the person has left (pending vacation only). */
    public record TeamLeaveRequestResponse(
            Long id,
            Long employeeId,
            String employeeName,
            String type,
            LocalDate startDate,
            LocalDate endDate,
            int days,
            String note,
            String status,
            String decisionReason,
            Instant decidedAt,
            Integer availableDays) {

        public static TeamLeaveRequestResponse from(LeaveRequest r, String employeeName, Integer availableDays) {
            return new TeamLeaveRequestResponse(r.getId(), r.getUserId(), employeeName, r.getType().name(),
                    r.getStartDate(), r.getEndDate(), r.getDays(), r.getNote(), r.getStatus().name(),
                    r.getDecisionReason(), r.getDecidedAt(), availableDays);
        }
    }
}
