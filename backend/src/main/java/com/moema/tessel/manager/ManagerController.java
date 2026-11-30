package com.moema.tessel.manager;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.moema.tessel.security.TesselUserDetails;
import com.moema.tessel.user.Role;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/** Manager side. SecurityConfig only lets ROLE_MANAGER in. */
@RestController
@RequestMapping("/api/manager")
public class ManagerController {

    private final UserRepository users;

    public ManagerController(UserRepository users) {
        this.users = users;
    }

    /** The manager's own team only: the team id comes from the session, never from the request. */
    @GetMapping("/team")
    public TeamResponse team(@AuthenticationPrincipal TesselUserDetails me) {
        List<TeamMemberResponse> members = users
                .findByTeamIdAndRoleOrderByFullNameAsc(me.getTeamId(), Role.EMPLOYEE)
                .stream()
                .filter(User::isActive)
                .map(TeamMemberResponse::from)
                .toList();
        return new TeamResponse(me.getTeamName(), members);
    }
}
