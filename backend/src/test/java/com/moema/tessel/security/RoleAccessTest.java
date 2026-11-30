package com.moema.tessel.security;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.moema.tessel.auth.AuthController;
import com.moema.tessel.employee.EmployeeController;
import com.moema.tessel.manager.ManagerController;
import com.moema.tessel.user.Role;
import com.moema.tessel.user.Team;
import com.moema.tessel.user.TeamRepository;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/**
 * Unit tests for the security rules: who can call which endpoint.
 * The database is replaced by mocks, so this runs with `mvn test`.
 */
@WebMvcTest(controllers = {AuthController.class, EmployeeController.class, ManagerController.class})
@Import(SecurityConfig.class)
class RoleAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository users;

    @MockitoBean
    private TeamRepository teams;

    private static TesselUserDetails employee() {
        return new TesselUserDetails(2L, "kenji.sato@example.com", "unused", "Kenji Sato",
                Role.EMPLOYEE, 1L, "Front Desk", true);
    }

    private static TesselUserDetails manager() {
        return new TesselUserDetails(1L, "aiko.tanaka@example.com", "unused", "Aiko Tanaka",
                Role.MANAGER, 1L, "Front Desk", true);
    }

    @Test
    void anonymousUserGets401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meReturnsTheLoggedInUser() throws Exception {
        mockMvc.perform(get("/api/auth/me").with(user(employee())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Kenji Sato"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.teamName").value("Front Desk"));
    }

    @Test
    void employeeCannotOpenManagerEndpoints() throws Exception {
        mockMvc.perform(get("/api/manager/team").with(user(employee())))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerCannotOpenEmployeeEndpoints() throws Exception {
        mockMvc.perform(get("/api/employee/home").with(user(manager())))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerSeesOwnTeamFromTheSession() throws Exception {
        when(users.findByTeamIdAndRoleOrderByFullNameAsc(1L, Role.EMPLOYEE)).thenReturn(List.of(
                new User("kenji.sato@example.com", "unused", "Kenji Sato", Role.EMPLOYEE, 1L)));

        mockMvc.perform(get("/api/manager/team").with(user(manager())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamName").value("Front Desk"))
                .andExpect(jsonPath("$.members[0].fullName").value("Kenji Sato"));

        // the team id came from the logged-in manager, not from the request
        verify(users).findByTeamIdAndRoleOrderByFullNameAsc(1L, Role.EMPLOYEE);
    }

    @Test
    void employeeHomeShowsTheirManager() throws Exception {
        when(teams.findById(1L)).thenReturn(Optional.of(new Team("Front Desk", 1L)));
        when(users.findById(1L)).thenReturn(Optional.of(
                new User("aiko.tanaka@example.com", "unused", "Aiko Tanaka", Role.MANAGER, 1L)));

        mockMvc.perform(get("/api/employee/home").with(user(employee())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Kenji Sato"))
                .andExpect(jsonPath("$.managerName").value("Aiko Tanaka"));
    }
}
