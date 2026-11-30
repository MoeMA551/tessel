package com.moema.tessel.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration test: real login against the demo data in PostgreSQL (Flyway V3).
 * Runs with `mvn verify` (needs `docker compose up db`, or CI).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowIT {

    private static final String PASSWORD = "demo1234";

    @Autowired
    private MockMvc mockMvc;

    private MockHttpSession logIn(String email) throws Exception {
        MvcResult result = mockMvc.perform(formLogin("/api/auth/login").user(email).password(PASSWORD))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void managerLogsInAndSeesOnlyTheirOwnTeam() throws Exception {
        MockHttpSession session = logIn("aiko.tanaka@example.com");

        mockMvc.perform(get("/api/manager/team").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamName").value("Front Desk"))
                .andExpect(jsonPath("$.members.length()").value(6))
                // Lena works in Housekeeping, a different team
                .andExpect(jsonPath("$.members[?(@.fullName == 'Lena Novak')]").isEmpty());
    }

    @Test
    void employeeLogsInAndSeesTheirManager() throws Exception {
        MockHttpSession session = logIn("kenji.sato@example.com");

        mockMvc.perform(get("/api/employee/home").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managerName").value("Aiko Tanaka"));
    }

    @Test
    void employeeIsBlockedFromManagerPages() throws Exception {
        MockHttpSession session = logIn("kenji.sato@example.com");

        mockMvc.perform(get("/api/manager/team").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void emailIsNotCaseSensitive() throws Exception {
        logIn("Aiko.Tanaka@Example.com");
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mockMvc.perform(formLogin("/api/auth/login").user("aiko.tanaka@example.com").password("wrong"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Wrong email or password"));
    }
}
