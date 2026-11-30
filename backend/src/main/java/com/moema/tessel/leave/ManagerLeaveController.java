package com.moema.tessel.leave;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.moema.tessel.leave.dto.LeaveDtos.DecisionInput;
import com.moema.tessel.leave.dto.LeaveDtos.LeaveRequestResponse;
import com.moema.tessel.leave.dto.LeaveDtos.TeamLeaveRequestResponse;
import com.moema.tessel.security.TesselUserDetails;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

import jakarta.validation.Valid;

/** Manager side of time off. SecurityConfig only lets ROLE_MANAGER into /api/manager/**. */
@RestController
@RequestMapping("/api/manager/leave-requests")
public class ManagerLeaveController {

    private final LeaveService leave;
    private final UserRepository users;

    public ManagerLeaveController(LeaveService leave, UserRepository users) {
        this.leave = leave;
        this.users = users;
    }

    /** ?status=pending (default) for the inbox, ?status=decided for the history. Own team only. */
    @GetMapping
    public List<TeamLeaveRequestResponse> list(@AuthenticationPrincipal TesselUserDetails me,
                                               @RequestParam(defaultValue = "pending") String status) {
        boolean pending = !"decided".equalsIgnoreCase(status);
        List<LeaveRequest> found = pending ? leave.pendingForTeam(me.getTeamId()) : leave.decidedForTeam(me.getTeamId());

        Map<Long, String> names = users.findAllById(found.stream().map(LeaveRequest::getUserId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(User::getId, User::getFullName, (a, b) -> a));

        return found.stream()
                .map(r -> TeamLeaveRequestResponse.from(r, names.getOrDefault(r.getUserId(), "Unknown"),
                        availableIfRelevant(r)))
                .toList();
    }

    @PostMapping("/{id}/approve")
    public LeaveRequestResponse approve(@AuthenticationPrincipal TesselUserDetails me,
                                        @PathVariable Long id,
                                        @Valid @RequestBody(required = false) DecisionInput input) {
        return LeaveRequestResponse.from(leave.decide(me, id, true, input == null ? null : input.reason()));
    }

    @PostMapping("/{id}/deny")
    public LeaveRequestResponse deny(@AuthenticationPrincipal TesselUserDetails me,
                                     @PathVariable Long id,
                                     @Valid @RequestBody(required = false) DecisionInput input) {
        return LeaveRequestResponse.from(leave.decide(me, id, false, input == null ? null : input.reason()));
    }

    /** For a waiting vacation request, show the manager how many days the person has left. */
    private Integer availableIfRelevant(LeaveRequest r) {
        if (!r.isPending() || !r.getType().usesBalance()) {
            return null;
        }
        return leave.balance(r.getUserId(), r.getStartDate().getYear()).available();
    }
}
