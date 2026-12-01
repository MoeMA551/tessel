package com.moema.tessel.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * Clocking in and explaining gaps, end to end against the real database.
 * Each test clears Kenji's rota and builds exactly the shift it needs; @Transactional rolls it all back.
 * Runs with `mvn verify` (needs `docker compose up db`, or CI).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AttendanceFlowIT {

    private static final String KENJI = "kenji.sato@example.com";
    private static final String AIKO = "aiko.tanaka@example.com";
    private static final String DANIEL = "daniel.okafor@example.com";
    private static final byte[] PDF = "%PDF-1.4 train delay notice".getBytes();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long kenjiId;

    @BeforeEach
    void clearKenjisRota() {
        kenjiId = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, KENJI);
        jdbc.update("DELETE FROM gap_files WHERE gap_id IN (SELECT id FROM gaps WHERE user_id = ?)", kenjiId);
        jdbc.update("DELETE FROM gaps WHERE user_id = ?", kenjiId);
        jdbc.update("DELETE FROM punches WHERE user_id = ?", kenjiId);
        jdbc.update("DELETE FROM shifts WHERE user_id = ?", kenjiId);
    }

    @Test
    void lateClockInIsExplainedWithAFileAndAccepted() throws Exception {
        shiftFor(kenjiId, Instant.now().minus(Duration.ofMinutes(30)), Duration.ofHours(8));
        MockHttpSession kenji = logIn(KENJI);
        MockHttpSession aiko = logIn(AIKO);

        MvcResult clockIn = mockMvc.perform(post("/api/employee/clock-in").session(kenji).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clockedIn").value(true))
                .andExpect(jsonPath("$.gap.type").value("LATE"))
                .andExpect(jsonPath("$.gap.minutes").value(Matchers.greaterThanOrEqualTo(29)))
                .andReturn();
        long gapId = ((Number) JsonPath.read(clockIn.getResponse().getContentAsString(), "$.gap.id")).longValue();

        // Kenji explains, with a PDF
        mockMvc.perform(multipart("/api/employee/gaps/" + gapId + "/justify")
                        .file(new MockMultipartFile("file", "delay.pdf", "application/pdf", PDF))
                        .param("reason", "Train was cancelled")
                        .session(kenji).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("JUSTIFIED"))
                .andExpect(jsonPath("$.fileName").value("delay.pdf"));

        // Aiko sees it and can download the file
        mockMvc.perform(get("/api/manager/gaps/to-review").session(aiko))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeZone").value("Europe/Berlin"))
                .andExpect(jsonPath("$.gaps[?(@.id == " + gapId + ")].employeeName").value("Kenji Sato"));
        MvcResult file = mockMvc.perform(get("/api/manager/gaps/" + gapId + "/file").session(aiko))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", Matchers.startsWith("attachment")))
                .andReturn();
        assertThat(file.getResponse().getContentAsByteArray()).isEqualTo(PDF);

        mockMvc.perform(post("/api/manager/gaps/" + gapId + "/accept").session(aiko).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        Integer logged = jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE target_type = 'gap' AND target_id = ?", Integer.class, gapId);
        assertThat(logged).isEqualTo(3); // created, justified, accepted
    }

    @Test
    void anotherTeamsManagerCannotSeeOrDecide() throws Exception {
        shiftFor(kenjiId, Instant.now().minus(Duration.ofMinutes(30)), Duration.ofHours(8));
        MockHttpSession kenji = logIn(KENJI);
        MockHttpSession daniel = logIn(DANIEL);
        long gapId = clockInAndGetGapId(kenji);
        mockMvc.perform(multipart("/api/employee/gaps/" + gapId + "/justify")
                        .file(new MockMultipartFile("file", "delay.pdf", "application/pdf", PDF))
                        .param("reason", "Train was cancelled")
                        .session(kenji).with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/manager/gaps/" + gapId + "/file").session(daniel))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/manager/gaps/" + gapId + "/accept").session(daniel).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void clockingInTwiceOrOutWithoutInIsRefused() throws Exception {
        MockHttpSession kenji = logIn(KENJI);

        mockMvc.perform(post("/api/employee/clock-out").session(kenji).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("You're not clocked in"));
        mockMvc.perform(post("/api/employee/clock-in").session(kenji).with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/employee/clock-in").session(kenji).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("You're already clocked in"));
    }

    @Test
    void leavingEarlyOpensAGap() throws Exception {
        shiftFor(kenjiId, Instant.now().minus(Duration.ofMinutes(1)), Duration.ofHours(8));
        MockHttpSession kenji = logIn(KENJI);

        mockMvc.perform(post("/api/employee/clock-in").session(kenji).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gap").isEmpty());
        mockMvc.perform(post("/api/employee/clock-out").session(kenji).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clockedIn").value(false))
                .andExpect(jsonPath("$.gap.type").value("EARLY_LEAVE"));
    }

    @Test
    void aShiftWithNoClockInBecomesMissed() throws Exception {
        shiftFor(kenjiId, Instant.now().minus(Duration.ofHours(10)), Duration.ofHours(8));
        MockHttpSession kenji = logIn(KENJI);

        mockMvc.perform(get("/api/employee/attendance").session(kenji))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gaps[?(@.type == 'MISSED')].minutes").value(480));
    }

    @Test
    void managerSeesWhoIsLateAndWhoIsIn() throws Exception {
        shiftFor(kenjiId, Instant.now().minus(Duration.ofMinutes(30)), Duration.ofHours(8));
        MockHttpSession kenji = logIn(KENJI);
        MockHttpSession aiko = logIn(AIKO);

        mockMvc.perform(get("/api/manager/attendance/now").session(aiko))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members[?(@.fullName == 'Kenji Sato')].state").value("LATE"));

        mockMvc.perform(post("/api/employee/clock-in").session(kenji).with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/manager/attendance/now").session(aiko))
                .andExpect(jsonPath("$.members[?(@.fullName == 'Kenji Sato')].state").value("IN"));
    }

    @Test
    void onlyPdfJpgOrPngCanBeAttached() throws Exception {
        shiftFor(kenjiId, Instant.now().minus(Duration.ofMinutes(30)), Duration.ofHours(8));
        MockHttpSession kenji = logIn(KENJI);
        long gapId = clockInAndGetGapId(kenji);

        mockMvc.perform(multipart("/api/employee/gaps/" + gapId + "/justify")
                        .file(new MockMultipartFile("file", "note.pdf", "application/pdf", "<script>".getBytes()))
                        .param("reason", "Train was cancelled")
                        .session(kenji).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Upload a PDF, JPG or PNG"));
    }

    // ---- helpers ----

    private void shiftFor(long userId, Instant start, Duration length) {
        jdbc.update("INSERT INTO shifts (user_id, site_id, start_at, end_at) VALUES (?, 1, ?, ?)",
                userId, Timestamp.from(start), Timestamp.from(start.plus(length)));
    }

    private long clockInAndGetGapId(MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/employee/clock-in").session(session).with(csrf()))
                .andExpect(status().isOk())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.gap.id")).longValue();
    }

    private MockHttpSession logIn(String email) throws Exception {
        MvcResult result = mockMvc.perform(formLogin("/api/auth/login").user(email).password("demo1234"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
