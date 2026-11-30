package com.moema.tessel.employee;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.moema.tessel.security.TesselUserDetails;
import com.moema.tessel.user.Team;
import com.moema.tessel.user.TeamRepository;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/** Employee side. SecurityConfig only lets ROLE_EMPLOYEE in. */
@RestController
@RequestMapping("/api/employee")
public class EmployeeController {

    private final TeamRepository teams;
    private final UserRepository users;

    public EmployeeController(TeamRepository teams, UserRepository users) {
        this.teams = teams;
        this.users = users;
    }

    @GetMapping("/home")
    public EmployeeHomeResponse home(@AuthenticationPrincipal TesselUserDetails me) {
        String managerName = teams.findById(me.getTeamId())
                .map(Team::getManagerId)
                .flatMap(users::findById)
                .map(User::getFullName)
                .orElse(null);
        return new EmployeeHomeResponse(me.getFullName(), me.getTeamName(), managerName);
    }
}
