package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.iacademy.cstimer.config.DemoDataConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-13 and HOM-43: with app.demo.enabled=true only demo@cstimer.test exists, with two sample sessions.
@SpringBootTest(properties = "app.demo.enabled=true")
@AutoConfigureMockMvc
@DirtiesContext
class DemoDataTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-demo-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired CommandLineRunner demoData;

    private String logIn() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"" + DemoDataConfig.DEMO_EMAIL + "\",\"password\":\"" + DemoDataConfig.DEMO_PASSWORD + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("token").asText();
    }

    private long sessionId(String name) {
        return jdbc.queryForObject("SELECT id FROM solve_sessions WHERE name = ?", Long.class, name);
    }

    @Test void onlyTheDemoAccountExistsWithTwoSampleSessions() throws Exception {
        assertThat(jdbc.queryForList("SELECT email FROM users", String.class)).containsExactly("demo@cstimer.test");
        assertThat(jdbc.queryForList("SELECT name FROM solve_sessions ORDER BY id", String.class))
                .containsExactly("Session 1", DemoDataConfig.SHORT_SESSION_NAME);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_settings", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT active_session_id FROM user_settings", Long.class)).isEqualTo(sessionId("Session 1"));
        long main = sessionId("Session 1");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, main)).isEqualTo(120);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ? AND penalty = 'DNF'", Integer.class, main)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ? AND penalty = 'PLUS_TWO'", Integer.class, main)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ? AND comment IS NOT NULL", Integer.class, main)).isGreaterThan(5);
        assertThat(jdbc.queryForObject("SELECT MIN(time_ms) >= 8000 AND MAX(time_ms) <= 25000 FROM solves", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class,
                sessionId(DemoDataConfig.SHORT_SESSION_NAME))).isEqualTo(5);
    }

    @Test void scramblesComeFromTheGenerator() {
        List<String> scrambles = jdbc.queryForList("SELECT scramble FROM solves", String.class);
        assertThat(scrambles).allSatisfy(s -> assertThat(s).matches("^[URFDLB][2']?( [URFDLB][2']?){19}$"));
        assertThat(scrambles.stream().distinct().count()).isEqualTo(scrambles.size());
    }

    @Test void runningTheSeedAgainAddsNothing() throws Exception {
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class);
        demoData.run(); // what a restart does
        demoData.run();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class)).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
    }

    @Test void statsMatchValuesComputedIndependentlyInSql() throws Exception {
        String token = logIn();
        long main = sessionId("Session 1");
        JsonNode stats = json.readTree(mvc.perform(get("/api/sessions/" + main + "/stats")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String effective = "CASE penalty WHEN 'PLUS_TWO' THEN time_ms + 2000 ELSE time_ms END";
        long best = jdbc.queryForObject("SELECT MIN(" + effective + ") FROM solves WHERE session_id = ? AND penalty <> 'DNF'", Long.class, main);
        long worst = jdbc.queryForObject("SELECT MAX(" + effective + ") FROM solves WHERE session_id = ? AND penalty <> 'DNF'", Long.class, main);
        double mean = jdbc.queryForObject("SELECT AVG(" + effective + ") FROM solves WHERE session_id = ? AND penalty <> 'DNF'", Double.class, main);
        assertThat(stats.get("count").asInt()).isEqualTo(120);
        assertThat(stats.get("dnfCount").asInt()).isEqualTo(3);
        assertThat(stats.get("single").get("best").get("timeMs").asLong()).isEqualTo(best);
        assertThat(stats.get("single").get("worst").get("timeMs").asLong()).isEqualTo(worst);
        assertThat(stats.get("sessionMean").get("timeMs").asLong()).isEqualTo(Math.round(mean));
        assertThat(stats.get("ao100").get("current").get("timeMs").isNumber()).isTrue(); // 120 solves: ao100 exists
        // Short session: mo3 has a value, ao100 does not.
        JsonNode shortStats = json.readTree(mvc.perform(get("/api/sessions/" + sessionId(DemoDataConfig.SHORT_SESSION_NAME) + "/stats")
                .header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString());
        assertThat(shortStats.get("mo3").get("current").get("timeMs").isNumber()).isTrue();
        assertThat(shortStats.get("ao100").get("current").isNull()).isTrue();
    }
}
