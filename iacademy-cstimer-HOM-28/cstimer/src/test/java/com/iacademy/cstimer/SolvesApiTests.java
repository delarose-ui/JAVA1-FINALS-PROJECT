package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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

// HOM-23: create and list solves. Written together with the endpoint: ownership (404 for another user),
// validation (400 in the starter's error format), defaults, newest-first order and pagination.
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class SolvesApiTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-solves-test-", ".db");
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

    private ResultActions postSolve(String token, long sessionId, String body) throws Exception {
        return call(post("/api/sessions/" + sessionId + "/solves").contentType("application/json").content(body), token);
    }

    private ResultActions listSolves(String token, long sessionId, String query) throws Exception {
        return call(get("/api/sessions/" + sessionId + "/solves" + query), token);
    }

    /** A request body with a valid scramble; {@code extra} is raw JSON such as {@code "penalty":"DNF"}. */
    private static String solveBody(long timeMs, String extra) {
        return "{\"timeMs\":" + timeMs + ",\"scramble\":\"" + SCRAMBLE + "\"" + (extra.isEmpty() ? "" : "," + extra) + "}";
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

    private int totalSolvesInDb() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class);
    }

    /** Saves a solve through the API with an explicit solvedAt and returns its id. */
    private long saveAt(String token, long sessionId, long timeMs, String solvedAt) throws Exception {
        ResultActions created = postSolve(token, sessionId, solveBody(timeMs, "\"solvedAt\":\"" + solvedAt + "\""))
                .andExpect(status().isCreated());
        return bodyOf(created).get("id").asLong();
    }

    // ---- create ----

    @Test void createReturns201AndTheSolveAppearsInTheDatabase() throws Exception {
        ResultActions created = postSolve(alexToken, alexSession, "{\"timeMs\":12345,\"scramble\":\"" + SCRAMBLE
                + "\",\"penalty\":\"NONE\",\"solvedAt\":\"2026-11-24T08:00:00Z\",\"comment\":\"clean solve\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.sessionId").value(alexSession))
                .andExpect(jsonPath("$.timeMs").value(12345))
                .andExpect(jsonPath("$.penalty").value("NONE"))
                .andExpect(jsonPath("$.effectiveTimeMs").value(12345))
                .andExpect(jsonPath("$.scramble").value(SCRAMBLE))
                .andExpect(jsonPath("$.comment").value("clean solve"))
                .andExpect(jsonPath("$.solvedAt").value("2026-11-24T08:00:00Z"));
        long id = bodyOf(created).get("id").asLong();

        assertThat(solveCountInDb(alexSession)).isEqualTo(1);
        var row = jdbc.queryForMap("SELECT session_id, time_ms, penalty, scramble, comment FROM solves WHERE id = ?", id);
        assertThat(((Number) row.get("session_id")).longValue()).isEqualTo(alexSession);
        assertThat(((Number) row.get("time_ms")).longValue()).isEqualTo(12345);
        assertThat(row.get("penalty")).isEqualTo("NONE");
        assertThat(row.get("scramble")).isEqualTo(SCRAMBLE);
        assertThat(row.get("comment")).isEqualTo("clean solve");

        listSolves(alexToken, alexSession, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @Test void penaltyDefaultsToNoneSolvedAtToNowAndCommentToNull() throws Exception {
        long before = System.currentTimeMillis();
        JsonNode solve = bodyOf(postSolve(alexToken, alexSession, solveBody(9870, "")).andExpect(status().isCreated()));
        long after = System.currentTimeMillis();

        assertThat(solve.get("penalty").asText()).isEqualTo("NONE");
        assertThat(solve.get("effectiveTimeMs").asLong()).isEqualTo(9870);
        assertThat(solve.path("comment").isNull() || solve.path("comment").isMissingNode()).isTrue();
        long solvedAt = java.time.Instant.parse(solve.get("solvedAt").asText()).toEpochMilli();
        assertThat(solvedAt).isBetween(before - 1000, after + 1000);
    }

    @Test void plusTwoAddsTwoSecondsToTheEffectiveTimeButKeepsTheRawTime() throws Exception {
        postSolve(alexToken, alexSession, solveBody(10000, "\"penalty\":\"PLUS_TWO\"")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeMs").value(10000))
                .andExpect(jsonPath("$.penalty").value("PLUS_TWO"))
                .andExpect(jsonPath("$.effectiveTimeMs").value(12000));
    }

    @Test void dnfHasNoEffectiveTime() throws Exception {
        JsonNode solve = bodyOf(postSolve(alexToken, alexSession, solveBody(10000, "\"penalty\":\"DNF\""))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.penalty").value("DNF"))
                .andExpect(jsonPath("$.timeMs").value(10000)));
        assertThat(solve.path("effectiveTimeMs").isNull() || solve.path("effectiveTimeMs").isMissingNode()).isTrue();
    }

    @Test void scrambleAndCommentAreTrimmedAndABlankCommentIsStoredAsNull() throws Exception {
        postSolve(alexToken, alexSession, "{\"timeMs\":8000,\"scramble\":\"  " + SCRAMBLE + "  \",\"comment\":\"  lockup on PLL \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scramble").value(SCRAMBLE))
                .andExpect(jsonPath("$.comment").value("lockup on PLL"));
        long blankId = bodyOf(postSolve(alexToken, alexSession,
                "{\"timeMs\":8000,\"scramble\":\"" + SCRAMBLE + "\",\"comment\":\"   \"}").andExpect(status().isCreated()))
                .get("id").asLong();
        assertThat(jdbc.queryForObject("SELECT comment FROM solves WHERE id = ?", String.class, blankId)).isNull();
    }

    @Test void theTimeBoundariesAreAccepted() throws Exception {
        postSolve(alexToken, alexSession, solveBody(1, "")).andExpect(status().isCreated());
        postSolve(alexToken, alexSession, solveBody(86_400_000, "")).andExpect(status().isCreated());
        assertThat(solveCountInDb(alexSession)).isEqualTo(2);
    }

    @Test void theCallerCannotChooseTheIdOrTheSession() throws Exception {
        // Extra fields are either ignored (201) or rejected (400), depending on Jackson's settings. Either way the
        // body can never move the solve to another session or pick its id.
        int status = postSolve(alexToken, alexSession, "{\"id\":999,\"sessionId\":" + beaSession
                + ",\"timeMs\":7000,\"scramble\":\"" + SCRAMBLE + "\"}").andReturn().getResponse().getStatus();
        assertThat(status).isIn(201, 400);
        assertThat(solveCountInDb(beaSession)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE id = 999", Integer.class)).isZero();
        assertThat(solveCountInDb(alexSession)).isEqualTo(status == 201 ? 1 : 0);
    }

    // ---- validation (400 in the starter's error format) ----

    private void assertRejectedWithFieldError(String body, String field) throws Exception {
        int rowsBefore = totalSolvesInDb();
        postSolve(alexToken, alexSession, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Check the request fields"))
                .andExpect(jsonPath("$.timeStamp").isNumber())
                .andExpect(jsonPath("$.fieldErrors." + field).exists());
        assertThat(totalSolvesInDb()).as("nothing is saved for: " + body).isEqualTo(rowsBefore);
    }

    private void assertRejectedAsInvalidBody(String body) throws Exception {
        int rowsBefore = totalSolvesInDb();
        postSolve(alexToken, alexSession, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid request body or parameter"));
        assertThat(totalSolvesInDb()).as("nothing is saved for: " + body).isEqualTo(rowsBefore);
    }

    @Test void timeMsIsRequiredAndMustBeBetween1And86400000() throws Exception {
        assertRejectedWithFieldError("{\"scramble\":\"" + SCRAMBLE + "\"}", "timeMs");
        assertRejectedWithFieldError(solveBody(0, ""), "timeMs");
        assertRejectedWithFieldError(solveBody(-5, ""), "timeMs");
        assertRejectedWithFieldError(solveBody(86_400_001, ""), "timeMs");
    }

    @Test void scrambleIsRequiredNotBlankAndAtMost500Characters() throws Exception {
        assertRejectedWithFieldError("{\"timeMs\":9000}", "scramble");
        assertRejectedWithFieldError("{\"timeMs\":9000,\"scramble\":\"   \"}", "scramble");
        assertRejectedWithFieldError("{\"timeMs\":9000,\"scramble\":\"" + "R ".repeat(251) + "\"}", "scramble");
        // exactly 500 characters is fine
        postSolve(alexToken, alexSession, "{\"timeMs\":9000,\"scramble\":\"" + "R".repeat(500) + "\"}")
                .andExpect(status().isCreated());
    }

    @Test void commentIsAtMost255Characters() throws Exception {
        assertRejectedWithFieldError(solveBody(9000, "\"comment\":\"" + "x".repeat(256) + "\""), "comment");
        postSolve(alexToken, alexSession, solveBody(9000, "\"comment\":\"" + "x".repeat(255) + "\""))
                .andExpect(status().isCreated());
    }

    @Test void anUnknownPenaltyAnInvalidDateOrBrokenJsonReturns400() throws Exception {
        assertRejectedAsInvalidBody(solveBody(9000, "\"penalty\":\"BOGUS\""));
        assertRejectedAsInvalidBody(solveBody(9000, "\"solvedAt\":\"yesterday\""));
        assertRejectedAsInvalidBody("{\"timeMs\":\"fast\",\"scramble\":\"" + SCRAMBLE + "\"}");
        assertRejectedAsInvalidBody("{\"timeMs\":9000,");
        assertRejectedAsInvalidBody("");
    }

    // ---- ownership ----

    @Test void postingToAnotherUsersSessionReturns404AndSavesNothing() throws Exception {
        postSolve(beaToken, alexSession, solveBody(9000, "")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Session not found"));
        assertThat(solveCountInDb(alexSession)).isZero();
        assertThat(totalSolvesInDb()).isZero();
    }

    @Test void listingAnotherUsersSessionReturns404NotTheirSolves() throws Exception {
        saveAt(alexToken, alexSession, 9000, "2026-11-24T08:00:00Z");
        listSolves(beaToken, alexSession, "").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Session not found"));
        listSolves(beaToken, alexSession, "?limit=1&before=1").andExpect(status().isNotFound());
    }

    @Test void aSessionThatDoesNotExistReturns404() throws Exception {
        postSolve(alexToken, 999_999, solveBody(9000, "")).andExpect(status().isNotFound());
        listSolves(alexToken, 999_999, "").andExpect(status().isNotFound());
    }

    @Test void anInvalidBodyToAnotherUsersSessionReturns400AndSavesNothing() throws Exception {
        // Body validation runs first, so this says nothing about whether the session exists; nothing is saved either way.
        postSolve(beaToken, alexSession, "{\"timeMs\":0,\"scramble\":\"\"}").andExpect(status().isBadRequest());
        assertThat(totalSolvesInDb()).isZero();
    }

    @Test void aNonNumericSessionIdReturns400() throws Exception {
        call(post("/api/sessions/abc/solves").contentType("application/json").content(solveBody(9000, "")), alexToken)
                .andExpect(status().isBadRequest());
        call(get("/api/sessions/abc/solves"), alexToken).andExpect(status().isBadRequest());
    }

    @Test void withoutATokenBothRoutesReturn401() throws Exception {
        mvc.perform(post("/api/sessions/" + alexSession + "/solves").contentType("application/json").content(solveBody(9000, "")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sessions/" + alexSession + "/solves")).andExpect(status().isUnauthorized());
        assertThat(totalSolvesInDb()).isZero();
    }

    // ---- list ----

    @Test void anEmptySessionListsAnEmptyArray() throws Exception {
        listSolves(alexToken, alexSession, "").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void solvesAreListedNewestFirstByTheirSolvedAtNotByInsertOrder() throws Exception {
        long middle = saveAt(alexToken, alexSession, 11000, "2026-11-24T08:05:00Z");
        long oldest = saveAt(alexToken, alexSession, 12000, "2026-11-24T08:00:00Z"); // saved later, solved earlier
        long newest = saveAt(alexToken, alexSession, 13000, "2026-11-24T08:10:00Z");

        listSolves(alexToken, alexSession, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(newest))
                .andExpect(jsonPath("$[1].id").value(middle))
                .andExpect(jsonPath("$[2].id").value(oldest))
                .andExpect(jsonPath("$[0].timeMs").value(13000));
    }

    @Test void solvesWithTheSameSolvedAtAreOrderedByIdNewestFirst() throws Exception {
        long first = saveAt(alexToken, alexSession, 9000, "2026-11-24T08:00:00Z");
        long second = saveAt(alexToken, alexSession, 9100, "2026-11-24T08:00:00Z");
        listSolves(alexToken, alexSession, "").andExpect(jsonPath("$[0].id").value(second))
                .andExpect(jsonPath("$[1].id").value(first));
    }

    @Test void aListContainsOnlyThatSessionsSolves() throws Exception {
        long mine = saveAt(alexToken, alexSession, 9000, "2026-11-24T08:00:00Z");
        saveAt(beaToken, beaSession, 5000, "2026-11-24T08:01:00Z");
        long secondSession = bodyOf(call(post("/api/sessions").contentType("application/json")
                .content("{\"name\":\"Weekend practice\"}"), alexToken).andExpect(status().isCreated())).get("id").asLong();
        saveAt(alexToken, secondSession, 7000, "2026-11-24T08:02:00Z");

        listSolves(alexToken, alexSession, "").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(mine))
                .andExpect(jsonPath("$[0].sessionId").value(alexSession));
        listSolves(alexToken, secondSession, "").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].timeMs").value(7000));
    }

    @Test void theListShowsPenaltyAndEffectiveTimeForEverySolve() throws Exception {
        postSolve(alexToken, alexSession, solveBody(10000, "\"penalty\":\"PLUS_TWO\",\"solvedAt\":\"2026-11-24T08:00:00Z\""));
        postSolve(alexToken, alexSession, solveBody(11000, "\"penalty\":\"DNF\",\"solvedAt\":\"2026-11-24T08:01:00Z\""));
        listSolves(alexToken, alexSession, "").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].penalty").value("DNF"))
                .andExpect(jsonPath("$[0].effectiveTimeMs").doesNotExist())
                .andExpect(jsonPath("$[1].penalty").value("PLUS_TWO"))
                .andExpect(jsonPath("$[1].timeMs").value(10000))
                .andExpect(jsonPath("$[1].effectiveTimeMs").value(12000));
    }

    // ---- pagination ----

    @Test void limitAndBeforeWalkThroughThePagesNewestFirst() throws Exception {
        List<Long> idsOldestFirst = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            idsOldestFirst.add(saveAt(alexToken, alexSession, 9000 + i, "2026-11-24T08:0" + i + ":00Z"));
        }
        long newest = idsOldestFirst.get(4), second = idsOldestFirst.get(3), third = idsOldestFirst.get(2),
                fourth = idsOldestFirst.get(1), oldest = idsOldestFirst.get(0);

        listSolves(alexToken, alexSession, "?limit=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(newest)).andExpect(jsonPath("$[1].id").value(second));
        listSolves(alexToken, alexSession, "?limit=2&before=" + second).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(third)).andExpect(jsonPath("$[1].id").value(fourth));
        listSolves(alexToken, alexSession, "?limit=2&before=" + fourth).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(oldest));
        listSolves(alexToken, alexSession, "?limit=2&before=" + oldest).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test void pagingDoesNotSkipOrRepeatSolvesThatShareASolvedAt() throws Exception {
        long a = saveAt(alexToken, alexSession, 9000, "2026-11-24T08:00:00Z");
        long b = saveAt(alexToken, alexSession, 9001, "2026-11-24T08:00:00Z");
        long c = saveAt(alexToken, alexSession, 9002, "2026-11-24T08:00:00Z");
        listSolves(alexToken, alexSession, "?limit=1").andExpect(jsonPath("$[0].id").value(c));
        listSolves(alexToken, alexSession, "?limit=1&before=" + c).andExpect(jsonPath("$[0].id").value(b));
        listSolves(alexToken, alexSession, "?limit=1&before=" + b).andExpect(jsonPath("$[0].id").value(a));
    }

    @Test void theDefaultPageHolds100SolvesAndTheLimitCapsAt500() throws Exception {
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < 505; i++) {
            rows.add(new Object[]{alexSession, 10_000 + i, SCRAMBLE, 1_700_000_000_000L + i * 1000L});
        }
        jdbc.batchUpdate("INSERT INTO solves (session_id, time_ms, penalty, scramble, solved_at) VALUES (?, ?, 'NONE', ?, ?)", rows);

        listSolves(alexToken, alexSession, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(100))
                .andExpect(jsonPath("$[0].timeMs").value(10_504)); // the newest of the 505
        listSolves(alexToken, alexSession, "?limit=500").andExpect(jsonPath("$.length()").value(500));
        listSolves(alexToken, alexSession, "?limit=1").andExpect(jsonPath("$.length()").value(1));
    }

    @Test void anOutOfRangeLimitOrAnUnusableBeforeReturns400() throws Exception {
        saveAt(alexToken, alexSession, 9000, "2026-11-24T08:00:00Z");
        for (String query : new String[]{"?limit=0", "?limit=-1", "?limit=501", "?limit=abc", "?before=abc"}) {
            listSolves(alexToken, alexSession, query).andExpect(status().isBadRequest());
        }
        // before must be one of this session's solves
        listSolves(alexToken, alexSession, "?before=999999").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("before must be the id of a solve in this session"));
        long beasSolve = saveAt(beaToken, beaSession, 5000, "2026-11-24T08:01:00Z");
        listSolves(alexToken, alexSession, "?before=" + beasSolve).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("before must be the id of a solve in this session"));
    }
}
