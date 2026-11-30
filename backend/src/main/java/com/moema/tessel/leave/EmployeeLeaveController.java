package com.moema.tessel.leave;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.moema.tessel.leave.dto.LeaveDtos.BalanceResponse;
import com.moema.tessel.leave.dto.LeaveDtos.CreateLeaveRequestInput;
import com.moema.tessel.leave.dto.LeaveDtos.DaysResponse;
import com.moema.tessel.leave.dto.LeaveDtos.LeaveRequestResponse;
import com.moema.tessel.leave.dto.LeaveDtos.MyLeaveResponse;
import com.moema.tessel.security.TesselUserDetails;

import jakarta.validation.Valid;

/** Employee side of time off. SecurityConfig only lets ROLE_EMPLOYEE into /api/employee/**. */
@RestController
@RequestMapping("/api/employee")
public class EmployeeLeaveController {

    private final LeaveService leave;

    public EmployeeLeaveController(LeaveService leave) {
        this.leave = leave;
    }

    /** This year's balance and all my requests, newest first. */
    @GetMapping("/leave")
    public MyLeaveResponse myLeave(@AuthenticationPrincipal TesselUserDetails me) {
        BalanceResponse balance = BalanceResponse.from(leave.balance(me.getId(), leave.today().getYear()));
        List<LeaveRequestResponse> requests = leave.myRequests(me.getId()).stream()
                .map(LeaveRequestResponse::from)
                .toList();
        return new MyLeaveResponse(balance, requests);
    }

    /** How many days off a date range costs, shown live in the request form. */
    @GetMapping("/leave/days")
    public DaysResponse days(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return new DaysResponse(leave.countWorkingDays(start, end));
    }

    @PostMapping("/leave-requests")
    public ResponseEntity<LeaveRequestResponse> create(@AuthenticationPrincipal TesselUserDetails me,
                                                       @Valid @RequestBody CreateLeaveRequestInput input) {
        LeaveRequest created = leave.create(me, input.type(), input.startDate(), input.endDate(), input.note());
        return ResponseEntity.status(HttpStatus.CREATED).body(LeaveRequestResponse.from(created));
    }
}
