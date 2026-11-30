package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.iacademy.cstimer.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Shared helpers for the API tests added from HOM-29 on: a temporary SQLite file per test context, register and log
 * in, and authenticated calls. Subclasses add {@code @SpringBootTest(properties = "app.demo.enabled=false")} and
 * {@code @AutoConfigureMockMvc}, and start each test from a clean database with {@code users.deleteAll()}
 * (everything else cascades from the user).
 */
abstract class ApiTestSupport {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-api-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    static final String PASSWORD = "Classroom123!";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ObjectMapper json;

    String registerAndLogIn(String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content(
                "{\"firstName\":\"Test\",\"lastName\":\"Cuber\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
        var result = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    long sessionOne(String email) {
        return jdbc.queryForObject("SELECT s.id FROM solve_sessions s JOIN users u ON u.id = s.user_id "
                + "WHERE u.email = ? ORDER BY s.id LIMIT 1", Long.class, email);
    }

    ResultActions call(AbstractMockHttpServletRequestBuilder<?> request, String token) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    /** Saves a solve through the API; penalty is NONE, PLUS_TWO or DNF. Returns its id. */
    long addSolve(String token, long sessionId, long timeMs, String penalty, String solvedAt) throws Exception {
        String bodyJson = "{\"timeMs\":" + timeMs + ",\"scramble\":\"R U R' U'\",\"penalty\":\"" + penalty + "\""
                + (solvedAt == null ? "" : ",\"solvedAt\":\"" + solvedAt + "\"") + "}";
        return body(call(post("/api/sessions/" + sessionId + "/solves").contentType("application/json").content(bodyJson), token)
                .andExpect(status().isCreated())).get("id").asLong();
    }

    /** Saves solves one second apart, starting 2026-11-01T08:00:00Z, so their order is unambiguous. */
    void addSolves(String token, long sessionId, Object... timesOrPenalties) throws Exception {
        int second = 0;
        for (Object item : timesOrPenalties) {
            String at = java.time.Instant.parse("2026-11-01T08:00:00Z").plusSeconds(second++).toString();
            if (item instanceof Long || item instanceof Integer) {
                addSolve(token, sessionId, ((Number) item).longValue(), "NONE", at);
            } else {
                String[] parts = item.toString().split(":"); // "PLUS_TWO:10000" or "DNF:12000"
                addSolve(token, sessionId, Long.parseLong(parts[1]), parts[0], at);
            }
        }
    }
}
