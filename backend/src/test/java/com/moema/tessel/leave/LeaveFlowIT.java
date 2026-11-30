package com.moema.tessel.leave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * The whole time-off flow against the real database: employee asks, manager decides.
 * @Transactional rolls every test back, so the demo data stays clean and tests can run again.
 * Runs with `mvn verify` (needs `docker compose up db`, or CI).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LeaveFlowIT {

    private static final String KENJI = "kenji.sato@example.com";
    private static final String AIKO = "aiko.tanaka@example.com";
    private static final String DANIEL = "daniel.okafor@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void employeeAsksAndTheirManagerApproves() throws Exception {
        MockHttpSession kenji = logIn(KENJI);
        MockHttpSession aiko = logIn(AIKO);
        LocalDate start = freeWeek();

        long id = createRequest(kenji, "VACATION", start, start.plusDays(2), "Family visit");

        // Aiko sees it in her inbox
        mockMvc.perform(get("/api/manager/leave-requests").session(aiko))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].employeeName").value("Kenji Sato"))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].note").value("Family visit"));

        mockMvc.perform(post("/api/manager/leave-requests/" + id + "/approve").session(aiko).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Kenji sees the decision
        mockMvc.perform(get("/api/employee/leave").session(kenji))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requests[?(@.id == " + id + ")].status").value("APPROVED"));

        // Both steps are in the audit log
        Integer logged = jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE target_type = 'leave_request' AND target_id = ?",
                Integer.class, id);
        assertThat(logged).isEqualTo(2);
    }

    @Test
    void approvedVacationMovesFromPendingToBooked() throws Exception {
        MockHttpSession kenji = logIn(KENJI);
        MockHttpSession aiko = logIn(AIKO);
        LocalDate start = freeWeek();
        // the balance on screen is for this year; skip the check if the request lands next year
        boolean sameYear = start.getYear() == LocalDate.now().getYear();

        int pendingBefore = balanceField(kenji, "pending");
        int bookedBefore = balanceField(kenji, "booked");

        long id = createRequest(kenji, "VACATION", start, start.plusDays(1), null);
        int days = 2; // Monday and Tuesday; freeWeek() has no holidays

        if (sameYear) {
            assertThat(balanceField(kenji, "pending")).isEqualTo(pendingBefore + days);
        }

        mockMvc.perform(post("/api/manager/leave-requests/" + id + "/approve").session(aiko).with(csrf()))
                .andExpect(status().isOk());

        if (sameYear) {
            assertThat(balanceField(kenji, "pending")).isEqualTo(pendingBefore);
            assertThat(balanceField(kenji, "booked")).isEqualTo(bookedBefore + days);
        }
    }

    @Test
    void managerOfAnotherTeamCannotDecide() throws Exception {
        MockHttpSession kenji = logIn(KENJI);
        MockHttpSession daniel = logIn(DANIEL);
        LocalDate start = freeWeek();
        long id = createRequest(kenji, "VACATION", start, start, null);

        mockMvc.perform(post("/api/manager/leave-requests/" + id + "/approve").session(daniel).with(csrf()))
                .andExpect(status().isNotFound());

        // and it doesn't show up in Daniel's inbox
        mockMvc.perform(get("/api/manager/leave-requests").session(daniel))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isEmpty());
    }

    @Test
    void denyingNeedsAReason() throws Exception {
        MockHttpSession kenji = logIn(KENJI);
        MockHttpSession aiko = logIn(AIKO);
        LocalDate start = freeWeek();
        long id = createRequest(kenji, "UNPAID", start, start, null);

        mockMvc.perform(post("/api/manager/leave-requests/" + id + "/deny").session(aiko).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Give a reason when you deny a request"));

        mockMvc.perform(post("/api/manager/leave-requests/" + id + "/deny").session(aiko).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Short-staffed that week\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DENIED"))
                .andExpect(jsonPath("$.decisionReason").value("Short-staffed that week"));
    }

    @Test
    void employeeCannotDecide() throws Exception {
        MockHttpSession kenji = logIn(KENJI);
        LocalDate start = freeWeek();
        long id = createRequest(kenji, "VACATION", start, start, null);

        mockMvc.perform(post("/api/manager/leave-requests/" + id + "/approve").session(kenji).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void badRequestsGetAClearMessage() throws Exception {
        MockHttpSession kenji = logIn(KENJI);
        LocalDate yesterday = LocalDate.now().minusDays(1);

        mockMvc.perform(post("/api/employee/leave-requests").session(kenji).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("VACATION", yesterday, yesterday, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Time off can't start in the past"));

        mockMvc.perform(post("/api/employee/leave-requests").session(kenji).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startDate\": \"2030-01-07\", \"endDate\": \"2030-01-07\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("type: is required"));
    }

    @Test
    void daysPreviewSkipsWeekendsAndHolidays() throws Exception {
        MockHttpSession kenji = logIn(KENJI);

        // Mon 21 to Sun 27 Dec 2026: 5 weekdays, minus Christmas Day (Fri 25) = 4
        mockMvc.perform(get("/api/employee/leave/days?start=2026-12-21&end=2026-12-27").session(kenji))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(4));
    }

    // ---- helpers ----

    private MockHttpSession logIn(String email) throws Exception {
        MvcResult result = mockMvc.perform(formLogin("/api/auth/login").user(email).password("demo1234"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private long createRequest(MockHttpSession session, String type, LocalDate start, LocalDate end, String note)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/employee/leave-requests").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(type, start, end, note)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private int balanceField(MockHttpSession session, String field) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/employee/leave").session(session))
                .andExpect(status().isOk())
                .andReturn();
        Number value = JsonPath.read(result.getResponse().getContentAsString(), "$.balance." + field);
        return value.intValue();
    }

    private static String json(String type, LocalDate start, LocalDate end, String note) {
        String noteJson = note == null ? "null" : "\"" + note + "\"";
        return "{\"type\": \"" + type + "\", \"startDate\": \"" + start + "\", \"endDate\": \"" + end
                + "\", \"note\": " + noteJson + "}";
    }

    /**
     * A Monday at least two weeks ahead whose Monday to Friday stays in one year,
     * has no public holiday, and where Kenji has no time off yet (in case you tried the app by hand).
     */
    private LocalDate freeWeek() {
        LocalDate monday = LocalDate.now().plusDays(14).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        while (!isFree(monday)) {
            monday = monday.plusWeeks(1);
        }
        return monday;
    }

    private boolean isFree(LocalDate monday) {
        LocalDate friday = monday.plusDays(4);
        if (monday.getYear() != friday.getYear()) {
            return false;
        }
        Integer holidays = jdbc.queryForObject(
                "SELECT count(*) FROM holidays WHERE holiday_date BETWEEN ? AND ?", Integer.class, monday, friday);
        Integer booked = jdbc.queryForObject(
                "SELECT count(*) FROM leave_requests r JOIN users u ON u.id = r.user_id "
                        + "WHERE u.email = ? AND r.status IN ('PENDING', 'APPROVED') "
                        + "AND r.start_date <= ? AND r.end_date >= ?",
                Integer.class, KENJI, friday, monday);
        return holidays != null && holidays == 0 && booked != null && booked == 0;
    }
}
