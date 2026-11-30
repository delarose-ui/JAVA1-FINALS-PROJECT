package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import com.iacademy.cstimer.repository.UserRepository;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-13: registration creates "Session 1" and a settings row in the same transaction; token lifetime is configurable.
@SpringBootTest(properties = {"app.demo.enabled=false", "spring.jwt.expiration=60000"})
@AutoConfigureMockMvc
class RegistrationDefaultsTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-register-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ObjectMapper json;

    @BeforeEach void clean() { users.deleteAll(); }

    private static final String BODY = """
            {"firstName":"New","lastName":"Cuber","email":"new@iacademy.test","password":"Classroom123!"}
            """;

    private int count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }

    private String loginToken() throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"new@iacademy.test\",\"password\":\"Classroom123!\"}"))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test void newUserCanLogInAndHasOneSessionAndOneSettingsRow() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content(BODY))
                .andExpect(status().isCreated());
        String token = loginToken();
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        assertThat(count("solve_sessions")).isEqualTo(1);
        assertThat(count("user_settings")).isEqualTo(1);
        Map<String, Object> session = jdbc.queryForMap("SELECT id, name FROM solve_sessions");
        assertThat(session.get("name")).isEqualTo("Session 1");
        Map<String, Object> settings = jdbc.queryForMap(
                "SELECT user_id, inspection_enabled, hide_time_while_running, time_precision, active_session_id FROM user_settings");
        assertThat(((Number) settings.get("active_session_id")).longValue()).isEqualTo(((Number) session.get("id")).longValue());
        assertThat(((Number) settings.get("inspection_enabled")).intValue()).isZero();
        assertThat(((Number) settings.get("hide_time_while_running")).intValue()).isZero();
        assertThat(((Number) settings.get("time_precision")).intValue()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT id FROM users WHERE email = 'new@iacademy.test'", Long.class))
                .isEqualTo(((Number) settings.get("user_id")).longValue());
    }

    @Test void duplicateEmailRegistrationLeavesNoExtraSessionOrSettingsRows() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content(BODY))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType("application/json").content(BODY))
                .andExpect(status().isConflict());
        assertThat(count("users")).isEqualTo(1);
        assertThat(count("solve_sessions")).isEqualTo(1);
        assertThat(count("user_settings")).isEqualTo(1);
    }

    @Test void tokenLifetimeComesFromApplicationProperties() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content(BODY))
                .andExpect(status().isCreated());
        String payload = new String(Base64.getUrlDecoder().decode(loginToken().split("\\.")[1]));
        var claims = json.readTree(payload);
        long lifetimeSeconds = claims.get("exp").asLong() - claims.get("iat").asLong();
        // spring.jwt.expiration=60000 ms is set for this test class; iat and exp are rounded separately, so allow 1 s.
        assertThat(lifetimeSeconds).isBetween(60L, 61L);
    }
}
