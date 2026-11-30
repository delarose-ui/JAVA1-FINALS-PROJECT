package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.iacademy.cstimer.repository.UserRepository;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-25: list, create, rename and delete sessions. Covers duplicates, ownership (404), the "keep one session" rule,
// moving the active session, and removing a session's solves from SQLite.
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class SessionsApiTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-sessions-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    private static final String ALEX = "alex@iacademy.test";
    private static final String BEA = "bea@iacademy.test";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ObjectMapper json;

    private String alexToken;
    private String beaToken;

    @BeforeEach void twoUsersEachWithSessionOne() throws Exception {
        users.deleteAll();
        alexToken = registerAndLogIn(ALEX);
        beaToken = registerAndLogIn(BEA);
    }

    // ---- helpers ----

    private String registerAndLogIn(String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content(
                "{\"firstName\":\"Test\",\"lastName\":\"Cuber\",\"email\":\"" + email + "\",\"password\":\"Classroom123!\"}"))
                .andExpect(status().isCreated());
        var result = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"" + email + "\",\"password\":\"Classroom123!\"}"))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private ResultActions createSession(String token, String name) throws Exception {
        return call(post("/api/sessions").contentType("application/json")
                .content("{\"name\":" + json.writeValueAsString(name) + "}"), token);
    }

    private ResultActions renameSession(String token, long id, String name) throws Exception {
        return call(put("/api/sessions/" + id).contentType("application/json")
                .content("{\"name\":" + json.writeValueAsString(name) + "}"), token);
    }

    private long idOf(ResultActions created) throws Exception {
        return json.readTree(created.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private long sessionOne(String email) {
        return jdbc.queryForObject("SELECT id FROM solve_sessions WHERE user_id = ? AND name = 'Session 1'",
                Long.class, userId(email));
    }

    private Long activeSessionId(String email) {
        return jdbc.queryForObject("SELECT active_session_id FROM user_settings WHERE user_id = ?",
                Long.class, userId(email));
    }

    private void addSolves(long sessionId, int count) {
        for (int i = 0; i < count; i++) {
            jdbc.update("INSERT INTO solves (session_id, time_ms, penalty, scramble, solved_at) VALUES (?, ?, 'NONE', 'R U R'' U''', ?)",
                    sessionId, 10_000 + i, System.currentTimeMillis());
        }
    }

    private int sessionCount(String email) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions WHERE user_id = ?", Integer.class, userId(email));
    }

    private int solveCountInDb(long sessionId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, sessionId);
    }

    // ---- list ----

    @Test void listShowsOnlyMySessionsWithSolveCounts() throws Exception {
        long one = sessionOne(ALEX);
        addSolves(one, 3);
        addSolves(sessionOne(BEA), 5); // another user's solves must not leak into my counts
        createSession(alexToken, "Weekend practice").andExpect(status().isCreated());

        call(get("/api/sessions"), alexToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(one))
                .andExpect(jsonPath("$[0].name").value("Session 1"))
                .andExpect(jsonPath("$[0].solveCount").value(3))
                .andExpect(jsonPath("$[1].name").value("Weekend practice"))
                .andExpect(jsonPath("$[1].solveCount").value(0));
        call(get("/api/sessions"), beaToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].solveCount").value(5));
    }

    // ---- create ----

    @Test void createReturns201WithTheNewSessionAndTrimsTheName() throws Exception {
        createSession(alexToken, "  Weekend practice  ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Weekend practice"))
                .andExpect(jsonPath("$.solveCount").value(0));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions WHERE user_id = ? AND name = 'Weekend practice'",
                Integer.class, userId(ALEX))).isEqualTo(1);
    }

    @Test void creatingASessionDoesNotChangeTheActiveSession() throws Exception {
        Long before = activeSessionId(ALEX);
        createSession(alexToken, "Another").andExpect(status().isCreated());
        assertThat(activeSessionId(ALEX)).isEqualTo(before);
    }

    @Test void nameIsRequiredAndLimitedToFiftyCharacters() throws Exception {
        for (String bad : new String[] {"", "   ", "x".repeat(51)}) {
            createSession(alexToken, bad).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.fieldErrors.name").exists());
        }
        call(post("/api/sessions").contentType("application/json").content("{}"), alexToken)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.name").exists());
        call(post("/api/sessions").contentType("application/json").content("{"), alexToken)
                .andExpect(status().isBadRequest());
        createSession(alexToken, "x".repeat(50)).andExpect(status().isCreated());
        createSession(alexToken, "a").andExpect(status().isCreated());
        assertThat(sessionCount(ALEX)).isEqualTo(3); // Session 1 + the two valid ones
    }

    @Test void duplicateNameIsRejectedWith409ButAnotherUserMayUseIt() throws Exception {
        createSession(alexToken, "Weekend practice").andExpect(status().isCreated());
        createSession(alexToken, "Weekend practice").andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("You already have a session named 'Weekend practice'"));
        createSession(alexToken, "  Weekend practice ").andExpect(status().isConflict()); // trimmed before comparing
        createSession(alexToken, "Session 1").andExpect(status().isConflict()); // the default session counts too
        createSession(beaToken, "Weekend practice").andExpect(status().isCreated());
        assertThat(sessionCount(ALEX)).isEqualTo(2);
    }

    // ---- rename ----

    @Test void renameReturns200AndKeepsTheSolves() throws Exception {
        long one = sessionOne(ALEX);
        addSolves(one, 2);
        renameSession(alexToken, one, "Main").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(one))
                .andExpect(jsonPath("$.name").value("Main"))
                .andExpect(jsonPath("$.solveCount").value(2));
        assertThat(jdbc.queryForObject("SELECT name FROM solve_sessions WHERE id = ?", String.class, one)).isEqualTo("Main");
        assertThat(solveCountInDb(one)).isEqualTo(2);
    }

    @Test void renamingToItsOwnNameIsAllowed() throws Exception {
        renameSession(alexToken, sessionOne(ALEX), "Session 1").andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Session 1"));
    }

    @Test void renamingToAnotherOfMySessionNamesReturns409() throws Exception {
        long second = idOf(createSession(alexToken, "Second").andExpect(status().isCreated()));
        renameSession(alexToken, second, "Session 1").andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT name FROM solve_sessions WHERE id = ?", String.class, second))
                .isEqualTo("Second");
    }

    @Test void renameValidatesTheName() throws Exception {
        long one = sessionOne(ALEX);
        renameSession(alexToken, one, "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.name").exists());
        renameSession(alexToken, one, "x".repeat(51)).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT name FROM solve_sessions WHERE id = ?", String.class, one)).isEqualTo("Session 1");
    }

    // ---- delete ----

    @Test void deleteReturns204AndRemovesItsSolvesFromSqlite() throws Exception {
        long one = sessionOne(ALEX);
        long second = idOf(createSession(alexToken, "Second").andExpect(status().isCreated()));
        addSolves(one, 4);
        addSolves(second, 2);
        addSolves(sessionOne(BEA), 1);

        call(delete("/api/sessions/" + one), alexToken).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions WHERE id = ?", Integer.class, one)).isZero();
        assertThat(solveCountInDb(one)).isZero();                 // its solves are gone
        assertThat(solveCountInDb(second)).isEqualTo(2);         // my other session is untouched
        assertThat(solveCountInDb(sessionOne(BEA))).isEqualTo(1); // so is another user's
        call(get("/api/sessions"), alexToken).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(second));
    }

    @Test void deletingTheLastSessionReturns400AndKeepsIt() throws Exception {
        long one = sessionOne(ALEX);
        addSolves(one, 2);
        call(delete("/api/sessions/" + one), alexToken).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("You must keep at least one session"));
        assertThat(sessionCount(ALEX)).isEqualTo(1);
        assertThat(solveCountInDb(one)).isEqualTo(2);
        assertThat(activeSessionId(ALEX)).isEqualTo(one);
    }

    @Test void deletingTheActiveSessionMovesTheActiveSessionToAnotherOne() throws Exception {
        long one = sessionOne(ALEX);
        long second = idOf(createSession(alexToken, "Second").andExpect(status().isCreated()));
        assertThat(activeSessionId(ALEX)).isEqualTo(one);

        call(delete("/api/sessions/" + one), alexToken).andExpect(status().isNoContent());

        assertThat(activeSessionId(ALEX)).isEqualTo(second); // moved, not cleared
    }

    @Test void deletingASessionThatIsNotActiveLeavesTheActiveSessionAlone() throws Exception {
        long one = sessionOne(ALEX);
        long second = idOf(createSession(alexToken, "Second").andExpect(status().isCreated()));
        call(delete("/api/sessions/" + second), alexToken).andExpect(status().isNoContent());
        assertThat(activeSessionId(ALEX)).isEqualTo(one);
        assertThat(sessionCount(ALEX)).isEqualTo(1);
    }

    // ---- ownership and unknown ids ----

    @Test void anotherUsersSessionReturns404ForRenameAndDeleteAndIsLeftUntouched() throws Exception {
        long beas = sessionOne(BEA);
        addSolves(beas, 2);
        renameSession(alexToken, beas, "Stolen").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        call(delete("/api/sessions/" + beas), alexToken).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT name FROM solve_sessions WHERE id = ?", String.class, beas)).isEqualTo("Session 1");
        assertThat(solveCountInDb(beas)).isEqualTo(2);
        assertThat(activeSessionId(BEA)).isEqualTo(beas);
    }

    @Test void ownershipIsCheckedBeforeTheKeepOneSessionRule() throws Exception {
        // Bea has exactly one session; Alex must get 404 (not 400) because it is not his.
        call(delete("/api/sessions/" + sessionOne(BEA)), alexToken).andExpect(status().isNotFound());
    }

    @Test void unknownSessionReturns404AndNonNumericIdReturns400() throws Exception {
        renameSession(alexToken, 999_999, "Nope").andExpect(status().isNotFound());
        call(delete("/api/sessions/999999"), alexToken).andExpect(status().isNotFound());
        call(delete("/api/sessions/abc"), alexToken).andExpect(status().isBadRequest());
        call(put("/api/sessions/abc").contentType("application/json").content("{\"name\":\"x\"}"), alexToken)
                .andExpect(status().isBadRequest());
    }

    // ---- security and docs ----

    @Test void everyRouteRequiresAToken() throws Exception {
        mvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/sessions").contentType("application/json").content("{\"name\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/sessions/1").contentType("application/json").content("{\"name\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/sessions/1")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        assertThat(sessionCount(ALEX)).isEqualTo(1);
    }

    @Test void allFourRoutesAreDocumentedInSwagger() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/sessions'].get").exists())
                .andExpect(jsonPath("$.paths['/api/sessions'].post").exists())
                .andExpect(jsonPath("$.paths['/api/sessions/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/sessions/{id}'].delete").exists());
    }
}
