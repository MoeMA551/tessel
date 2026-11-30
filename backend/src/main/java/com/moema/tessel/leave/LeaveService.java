package com.moema.tessel.leave;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moema.tessel.audit.AuditLog;
import com.moema.tessel.common.ApiException;
import com.moema.tessel.security.TesselUserDetails;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/** All the time-off rules live here, so controllers stay thin and the rules are easy to test. */
@Service
public class LeaveService {

    /** Requests that hold days: waiting or approved. */
    private static final Set<LeaveStatus> ACTIVE = EnumSet.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);
    private static final int MAX_RANGE_DAYS = 366;

    private final LeaveRequestRepository requests;
    private final LeaveBalanceRepository balances;
    private final HolidayRepository holidays;
    private final UserRepository users;
    private final AuditLog auditLog;
    private final Clock clock;
    private final int defaultDays;

    public LeaveService(LeaveRequestRepository requests,
                        LeaveBalanceRepository balances,
                        HolidayRepository holidays,
                        UserRepository users,
                        AuditLog auditLog,
                        Clock clock,
                        @Value("${tessel.leave.default-days:25}") int defaultDays) {
        this.requests = requests;
        this.balances = balances;
        this.holidays = holidays;
        this.users = users;
        this.auditLog = auditLog;
        this.clock = clock;
        this.defaultDays = defaultDays;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Monday to Friday between the dates, minus public holidays. */
    public int countWorkingDays(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            return 0;
        }
        if (start.plusDays(MAX_RANGE_DAYS).isBefore(end)) {
            throw ApiException.badRequest("Choose a range of one year or less");
        }
        Set<LocalDate> holidayDates = holidays.findByHolidayDateBetween(start, end).stream()
                .map(Holiday::getHolidayDate)
                .collect(Collectors.toSet());
        return WorkingDays.count(start, end, holidayDates);
    }

    /** Vacation days for one person and year. Creates the yearly allowance the first time it's needed. */
    @Transactional
    public BalanceSummary balance(Long userId, int year) {
        int total = balances.findByUserIdAndLeaveYear(userId, year)
                .orElseGet(() -> balances.save(new LeaveBalance(userId, year, defaultDays)))
                .getDaysTotal();

        List<LeaveRequest> holding = requests.findByUserIdAndTypeAndStatusInAndStartDateBetween(
                userId, LeaveType.VACATION, ACTIVE, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));

        LocalDate today = today();
        int taken = 0;
        int booked = 0;
        int pending = 0;
        for (LeaveRequest request : holding) {
            if (request.isPending()) {
                pending += request.getDays();
            } else if (request.getEndDate().isBefore(today)) {
                taken += request.getDays();
            } else {
                booked += request.getDays();
            }
        }
        int available = total - taken - booked - pending;
        return new BalanceSummary(year, total, taken, booked, pending, available);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequest> myRequests(Long userId) {
        return requests.findByUserIdOrderByStartDateDesc(userId);
    }

    /** An employee asks for time off. */
    @Transactional
    public LeaveRequest create(TesselUserDetails employee, LeaveType type, LocalDate start, LocalDate end, String note) {
        if (end.isBefore(start)) {
            throw ApiException.badRequest("The end date is before the start date");
        }
        if (start.isBefore(today())) {
            throw ApiException.badRequest("Time off can't start in the past");
        }
        if (start.getYear() != end.getYear()) {
            throw ApiException.badRequest("Split time off over New Year into two requests, one per year");
        }
        int days = countWorkingDays(start, end);
        if (days == 0) {
            throw ApiException.badRequest("Those dates are all weekends or public holidays");
        }
        if (requests.countOverlapping(employee.getId(), ACTIVE, start, end) > 0) {
            throw ApiException.badRequest("You already have time off on some of these days");
        }
        if (type.usesBalance()) {
            int available = balance(employee.getId(), start.getYear()).available();
            if (days > available) {
                throw ApiException.badRequest(
                        "Not enough vacation days: this needs " + days + " and you have " + available + " left");
            }
        }

        LeaveRequest saved = requests.save(new LeaveRequest(employee.getId(), type, start, end, days, clean(note)));
        auditLog.record(employee.getId(), "LEAVE_REQUESTED", "leave_request", saved.getId(),
                Map.of("type", type.name(), "days", days));
        return saved;
    }

    /** A manager approves or denies a waiting request from their own team. */
    @Transactional
    public LeaveRequest decide(TesselUserDetails manager, Long requestId, boolean approve, String reason) {
        LeaveRequest request = requests.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        User employee = users.findById(request.getUserId())
                .orElseThrow(() -> ApiException.notFound("Request not found"));

        // Another team's request: answer as if it doesn't exist, so nothing leaks
        if (!employee.getTeamId().equals(manager.getTeamId())) {
            throw ApiException.notFound("Request not found");
        }
        if (!request.isPending()) {
            throw ApiException.conflict("This request was already " + request.getStatus().name().toLowerCase());
        }
        String cleanReason = clean(reason);
        if (!approve && cleanReason == null) {
            throw ApiException.badRequest("Give a reason when you deny a request");
        }

        Instant now = Instant.now(clock);
        if (approve) {
            request.approve(manager.getId(), cleanReason, now);
        } else {
            request.deny(manager.getId(), cleanReason, now);
        }

        Map<String, Object> details = new HashMap<>();
        details.put("employeeId", employee.getId());
        details.put("days", request.getDays());
        if (cleanReason != null) {
            details.put("reason", cleanReason);
        }
        auditLog.record(manager.getId(), approve ? "LEAVE_APPROVED" : "LEAVE_DENIED", "leave_request",
                request.getId(), details);
        return request;
    }

    @Transactional(readOnly = true)
    public List<LeaveRequest> pendingForTeam(Long teamId) {
        return requests.findPendingForTeam(teamId);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequest> decidedForTeam(Long teamId) {
        return requests.findDecidedForTeam(teamId);
    }

    private static String clean(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.strip();
    }
}
