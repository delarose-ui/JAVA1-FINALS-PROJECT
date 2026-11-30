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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-24: change penalty/comment (PATCH), delete one solve, reset a session. The ownership tests (another user gets
// 404 on patch, delete and reset) are part of this class on purpose, as the ticket's review note asks.
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class SolveManagementApiTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-solve-management-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    private static final String ALEX = "alex@iacademy.test";
    private static final String BEA = "bea@iacademy.test";
    private static final String SCRAMBLE = "R U2 F' D L2 B";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ObjectMapper json;

    private String alexToken;
    private String beaToken;
    private long alexSession;
    private long beaSession;

    @BeforeEach void twoUsersEachWithSessionOne() throws Exception {
        users.deleteAll();
        alexToken = registerAndLogIn(ALEX);
        beaToken = registerAndLogIn(BEA);
        alexSession = sessionOne(ALEX);
        beaSession = sessionOne(BEA);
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

    private ResultActions patchSolve(String token, long solveId, String body) throws Exception {
        return call(patch("/api/solves/" + solveId).contentType("application/json").content(body), token);
    }

    private ResultActions deleteSolve(String token, long solveId) throws Exception {
        return call(delete("/api/solves/" + solveId), token);
    }

    private ResultActions resetSession(String token, long sessionId) throws Exception {
        return call(delete("/api/sessions/" + sessionId + "/solves"), token);
    }

    private ResultActions listSolves(String token, long sessionId) throws Exception {
        return call(get("/api/sessions/" + sessionId + "/solves"), token);
    }

    /** Saves a solve through the API and returns its id. {@code extra} is raw JSON such as {@code "penalty":"DNF"}. */
    private long save(String token, long sessionId, long timeMs, String extra) throws Exception {
        String body = "{\"timeMs\":" + timeMs + ",\"scramble\":\"" + SCRAMBLE + "\"" + (extra.isEmpty() ? "" : "," + extra) + "}";
        ResultActions created = call(post("/api/sessions/" + sessionId + "/solves")
                .contentType("application/json").content(body), token).andExpect(status().isCreated());
        return json.readTree(created.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private JsonNode bodyOf(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private long sessionOne(String email) {
        return jdbc.queryForObject("SELECT id FROM solve_sessions WHERE user_id = ? AND name = 'Session 1'",
                Long.class, userId(email));
    }

    private int solveCountInDb(long sessionId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, sessionId);
    }

    private boolean existsInDb(long solveId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE id = ?", Integer.class, solveId) == 1;
    }

    private String penaltyInDb(long solveId) {
        return jdbc.queryForObject("SELECT penalty FROM solves WHERE id = ?", String.class, solveId);
    }

    private String commentInDb(long solveId) {
        return jdbc.queryForObject("SELECT comment FROM solves WHERE id = ?", String.class, solveId);
    }

    private long timeInDb(long solveId) {
        return jdbc.queryForObject("SELECT time_ms FROM solves WHERE id = ?", Long.class, solveId);
    }

    private static boolean isNullOrMissing(JsonNode node) {
        return node.isNull() || node.isMissingNode();
    }

    // ---- PATCH: penalty ----

    @Test void plusTwoDnfAndNoneChangeTheEffectiveTimeAndNeverTheRawTime() throws Exception {
        long id = save(alexToken, alexSession, 10000, "");

        patchSolve(alexToken, id, "{\"penalty\":\"PLUS_TWO\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.sessionId").value(alexSession))
                .andExpect(jsonPath("$.timeMs").value(10000))
                .andExpect(jsonPath("$.penalty").value("PLUS_TWO"))
                .andExpect(jsonPath("$.effectiveTimeMs").value(12000));
        assertThat(penaltyInDb(id)).isEqualTo("PLUS_TWO");

        JsonNode dnf = bodyOf(patchSolve(alexToken, id, "{\"penalty\":\"DNF\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.penalty").value("DNF")).andExpect(jsonPath("$.timeMs").value(10000)));
        assertThat(isNullOrMissing(dnf.path("effectiveTimeMs"))).isTrue();
        assertThat(penaltyInDb(id)).isEqualTo("DNF");

        patchSolve(alexToken, id, "{\"penalty\":\"NONE\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.penalty").value("NONE"))
                .andExpect(jsonPath("$.effectiveTimeMs").value(10000));
        assertThat(penaltyInDb(id)).isEqualTo("NONE");
        assertThat(timeInDb(id)).isEqualTo(10000);
    }

    @Test void thePatchedPenaltyShowsInTheList() throws Exception {
        long id = save(alexToken, alexSession, 9000, "");
        patchSolve(alexToken, id, "{\"penalty\":\"PLUS_TWO\"}").andExpect(status().isOk());
        listSolves(alexToken, alexSession).andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].penalty").value("PLUS_TWO"))
                .andExpect(jsonPath("$[0].effectiveTimeMs").value(11000));
    }

    @Test void aPenaltyPatchLeavesTheCommentAlone() throws Exception {
        long id = save(alexToken, alexSession, 9000, "\"comment\":\"lockup on PLL\"");
        patchSolve(alexToken, id, "{\"penalty\":\"DNF\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("lockup on PLL"));
        assertThat(commentInDb(id)).isEqualTo("lockup on PLL");
    }

    // ---- PATCH: comment ----

    @Test void aCommentCanBeSetChangedAndClearedAndAPenaltyIsLeftAlone() throws Exception {
        long id = save(alexToken, alexSession, 9000, "\"penalty\":\"PLUS_TWO\"");

        patchSolve(alexToken, id, "{\"comment\":\"  lockup on PLL \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("lockup on PLL"))
                .andExpect(jsonPath("$.penalty").value("PLUS_TWO"))
                .andExpect(jsonPath("$.effectiveTimeMs").value(11000));
        assertThat(commentInDb(id)).isEqualTo("lockup on PLL");

        patchSolve(alexToken, id, "{\"comment\":\"slow cross\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("slow cross"));

        JsonNode cleared = bodyOf(patchSolve(alexToken, id, "{\"comment\":null}").andExpect(status().isOk()));
        assertThat(isNullOrMissing(cleared.path("comment"))).isTrue();
        assertThat(commentInDb(id)).isNull();

        patchSolve(alexToken, id, "{\"comment\":\"again\"}").andExpect(status().isOk());
        patchSolve(alexToken, id, "{\"comment\":\"   \"}").andExpect(status().isOk());
        assertThat(commentInDb(id)).as("a blank comment clears it").isNull();
        assertThat(penaltyInDb(id)).isEqualTo("PLUS_TWO");
    }

    @Test void penaltyAndCommentCanBeChangedTogether() throws Exception {
        long id = save(alexToken, alexSession, 9000, "");
        patchSolve(alexToken, id, "{\"penalty\":\"DNF\",\"comment\":\"popped\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.penalty").value("DNF"))
                .andExpect(jsonPath("$.comment").value("popped"));
        assertThat(penaltyInDb(id)).isEqualTo("DNF");
        assertThat(commentInDb(id)).isEqualTo("popped");
    }

    @Test void aCommentOf255CharactersIsAcceptedAnd256IsRejected() throws Exception {
        long id = save(alexToken, alexSession, 9000, "");
        patchSolve(alexToken, id, "{\"comment\":\"" + "x".repeat(255) + "\"}").andExpect(status().isOk());
        patchSolve(alexToken, id, "{\"comment\":\"" + "y".repeat(256) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Check the request fields"))
                .andExpect(jsonPath("$.fieldErrors.comment").exists());
        assertThat(commentInDb(id)).isEqualTo("x".repeat(255));
    }

    @Test void patchCannotChangeTheTimeScrambleDateOrSession() throws Exception {
        long id = save(alexToken, alexSession, 9000, "\"solvedAt\":\"2026-11-24T08:00:00Z\"");
        // Extra fields are ignored (200 with only the comment applied) or rejected (400); the solve never moves or changes.
        int status = patchSolve(alexToken, id, "{\"comment\":\"ok\",\"timeMs\":1,\"scramble\":\"U\",\"sessionId\":" + beaSession
                + ",\"solvedAt\":\"2020-01-01T00:00:00Z\"}").andReturn().getResponse().getStatus();
        assertThat(status).isIn(200, 400);
        assertThat(timeInDb(id)).isEqualTo(9000);
        assertThat(jdbc.queryForObject("SELECT scramble FROM solves WHERE id = ?", String.class, id)).isEqualTo(SCRAMBLE);
        assertThat(jdbc.queryForObject("SELECT session_id FROM solves WHERE id = ?", Long.class, id)).isEqualTo(alexSession);
        listSolves(alexToken, alexSession).andExpect(jsonPath("$[0].solvedAt").value("2026-11-24T08:00:00Z"));
    }

    // ---- PATCH: 400 ----

    @Test void anEmptyPatchBodyReturns400AndChangesNothing() throws Exception {
        long id = save(alexToken, alexSession, 9000, "\"penalty\":\"PLUS_TWO\",\"comment\":\"keep\"");
        for (String body : new String[]{"{}", "", "[]", "{\"timeMs\":1}", "{\"unknown\":true}"}) {
            patchSolve(alexToken, id, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
        assertThat(penaltyInDb(id)).isEqualTo("PLUS_TWO");
        assertThat(commentInDb(id)).isEqualTo("keep");
        assertThat(timeInDb(id)).isEqualTo(9000);
    }

    @Test void aNullOrUnknownPenaltyReturns400AndChangesNothing() throws Exception {
        long id = save(alexToken, alexSession, 9000, "\"comment\":\"keep\"");
        patchSolve(alexToken, id, "{\"penalty\":null}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("penalty must be NONE, PLUS_TWO or DNF"));
        patchSolve(alexToken, id, "{\"penalty\":\"BOGUS\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request body or parameter"));
        patchSolve(alexToken, id, "{\"penalty\":null,\"comment\":\"changed\"}").andExpect(status().isBadRequest());
        assertThat(penaltyInDb(id)).isEqualTo("NONE");
        assertThat(commentInDb(id)).as("a rejected patch applies none of its fields").isEqualTo("keep");
    }

    // ---- DELETE one solve ----

    @Test void deleteReturns204AndTheSolveIsGoneFromTheListAndTheDatabase() throws Exception {
        long keep = save(alexToken, alexSession, 9000, "\"solvedAt\":\"2026-11-24T08:00:00Z\"");
        long gone = save(alexToken, alexSession, 9100, "\"solvedAt\":\"2026-11-24T08:01:00Z\"");

        deleteSolve(alexToken, gone).andExpect(status().isNoContent());

        assertThat(existsInDb(gone)).isFalse();
        assertThat(existsInDb(keep)).isTrue();
        listSolves(alexToken, alexSession).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(keep));
        call(get("/api/sessions"), alexToken).andExpect(jsonPath("$[0].solveCount").value(1));
    }

    @Test void deletingTheSameSolveTwiceReturns404TheSecondTime() throws Exception {
        long id = save(alexToken, alexSession, 9000, "");
        deleteSolve(alexToken, id).andExpect(status().isNoContent());
        deleteSolve(alexToken, id).andExpect(status().isNotFound());
        patchSolve(alexToken, id, "{\"penalty\":\"DNF\"}").andExpect(status().isNotFound());
    }

    // ---- reset a session ----

    @Test void resetDeletesEverySolveOfTheSessionButKeepsTheSessionAndOtherData() throws Exception {
        for (int i = 0; i < 5; i++) {
            save(alexToken, alexSession, 9000 + i, "");
        }
        long secondSession = json.readTree(call(post("/api/sessions").contentType("application/json")
                .content("{\"name\":\"Weekend practice\"}"), alexToken).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        long otherSessionSolve = save(alexToken, secondSession, 7000, "");
        long beasSolve = save(beaToken, beaSession, 6000, "");

        resetSession(alexToken, alexSession).andExpect(status().isNoContent());

        assertThat(solveCountInDb(alexSession)).isZero();
        listSolves(alexToken, alexSession).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions WHERE id = ?", Integer.class, alexSession))
                .as("the session itself stays").isEqualTo(1);
        assertThat(existsInDb(otherSessionSolve)).as("another session of the same user").isTrue();
        assertThat(existsInDb(beasSolve)).as("another user's solves").isTrue();
        call(get("/api/sessions"), alexToken).andExpect(jsonPath("$[0].solveCount").value(0))
                .andExpect(jsonPath("$[1].solveCount").value(1));
    }

    @Test void resettingAnEmptySessionReturns204AndSavingStillWorksAfterAReset() throws Exception {
        resetSession(alexToken, alexSession).andExpect(status().isNoContent());
        save(alexToken, alexSession, 9000, "");
        resetSession(alexToken, alexSession).andExpect(status().isNoContent());
        save(alexToken, alexSession, 9500, "");
        listSolves(alexToken, alexSession).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].timeMs").value(9500));
    }

    // ---- ownership: another user always gets 404 and nothing changes ----

    @Test void anotherUserCannotPatchAnotherUsersSolve() throws Exception {
        long id = save(alexToken, alexSession, 9000, "\"comment\":\"mine\"");
        patchSolve(beaToken, id, "{\"penalty\":\"DNF\"}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Solve not found"));
        patchSolve(beaToken, id, "{\"comment\":\"hacked\"}").andExpect(status().isNotFound());
        assertThat(penaltyInDb(id)).isEqualTo("NONE");
        assertThat(commentInDb(id)).isEqualTo("mine");
    }

    @Test void anotherUserCannotDeleteAnotherUsersSolve() throws Exception {
        long id = save(alexToken, alexSession, 9000, "");
        deleteSolve(beaToken, id).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Solve not found"));
        assertThat(existsInDb(id)).isTrue();
        listSolves(alexToken, alexSession).andExpect(jsonPath("$.length()").value(1));
    }

    @Test void anotherUserCannotResetAnotherUsersSession() throws Exception {
        save(alexToken, alexSession, 9000, "");
        save(alexToken, alexSession, 9100, "");
        resetSession(beaToken, alexSession).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Session not found"));
        assertThat(solveCountInDb(alexSession)).isEqualTo(2);
    }

    @Test void anUnknownSolveOrSessionIdReturns404() throws Exception {
        patchSolve(alexToken, 999_999, "{\"penalty\":\"DNF\"}").andExpect(status().isNotFound());
        deleteSolve(alexToken, 999_999).andExpect(status().isNotFound());
        resetSession(alexToken, 999_999).andExpect(status().isNotFound());
    }

    @Test void aNonNumericIdReturns400() throws Exception {
        call(patch("/api/solves/abc").contentType("application/json").content("{\"penalty\":\"DNF\"}"), alexToken)
                .andExpect(status().isBadRequest());
        call(delete("/api/solves/abc"), alexToken).andExpect(status().isBadRequest());
        call(delete("/api/sessions/abc/solves"), alexToken).andExpect(status().isBadRequest());
    }

    @Test void withoutATokenAllThreeRoutesReturn401AndNothingChanges() throws Exception {
        long id = save(alexToken, alexSession, 9000, "");
        mvc.perform(patch("/api/solves/" + id).contentType("application/json").content("{\"penalty\":\"DNF\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/solves/" + id)).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/sessions/" + alexSession + "/solves")).andExpect(status().isUnauthorized());
        assertThat(existsInDb(id)).isTrue();
        assertThat(penaltyInDb(id)).isEqualTo("NONE");
    }
}
