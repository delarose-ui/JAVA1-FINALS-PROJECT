package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.iacademy.cstimer.entity.*;
import com.iacademy.cstimer.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.assertj.core.api.Assertions.*;

// Verifies schema.sql: five tables, enforced foreign keys, cascades and CHECK constraints (HOM-12).
@SpringBootTest(properties = "app.demo.enabled=false")
class SchemaTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-schema-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired SolveSessionRepository sessions;
    @Autowired SolveRepository solves;
    @Autowired UserSettingsRepository settings;

    // Spring cannot always map SQLite error codes to DataIntegrityViolationException, so the tests check
    // the underlying SQLite error instead: any constraint failure reports SQLITE_CONSTRAINT_*.

    @BeforeEach void clean() { users.deleteAll(); }

    private User newUser(String email) {
        User u = new User(); u.setFirstName("Test"); u.setLastName("Cuber"); u.setEmail(email);
        u.setPassword("x");
        u.setAuthorities(new ArrayList<>(List.of(new Authority("ROLE_USER"))));
        return users.save(u);
    }

    @Test void allFiveTablesExistAndForeignKeysAreOn() {
        List<String> tables = jdbc.queryForList(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'", String.class);
        assertThat(tables).contains("users", "user_authorities", "solve_sessions", "solves", "user_settings");
        assertThat(jdbc.queryForObject("PRAGMA foreign_keys", Integer.class)).isEqualTo(1);
    }

    @Test void deletingUserDeletesSessionsSolvesAndSettings() {
        User u = newUser("cascade@iacademy.test");
        SolveSession s = sessions.save(new SolveSession(u, "Session 1"));
        solves.save(new Solve(s, 12340, "R U R' U'", new Date()));
        UserSettings st = new UserSettings(u);
        st.setActiveSessionId(s.getId());
        settings.save(st);

        jdbc.update("DELETE FROM users WHERE id = ?", u.getId());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_settings", Integer.class)).isZero();
    }

    @Test void deletingActiveSessionClearsSettingsPointer() {
        User u = newUser("active@iacademy.test");
        SolveSession s = sessions.save(new SolveSession(u, "Session 1"));
        UserSettings st = new UserSettings(u);
        st.setActiveSessionId(s.getId());
        settings.save(st);

        jdbc.update("DELETE FROM solve_sessions WHERE id = ?", s.getId());

        assertThat(jdbc.queryForObject("SELECT active_session_id FROM user_settings WHERE user_id = ?",
                Long.class, u.getId())).isNull();
        assertThat(settings.findById(u.getId())).isPresent();
    }

    @Test void invalidPenaltyIsRejectedByCheckConstraint() {
        User u = newUser("penalty@iacademy.test");
        SolveSession s = sessions.save(new SolveSession(u, "Session 1"));
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO solves (session_id, time_ms, penalty, scramble, solved_at) VALUES (?, 1000, 'BOGUS', 'R', CURRENT_TIMESTAMP)",
                s.getId())).isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("SQLITE_CONSTRAINT");
    }

    @Test void negativeTimeAndBadPrecisionAreRejected() {
        User u = newUser("checks@iacademy.test");
        SolveSession s = sessions.save(new SolveSession(u, "Session 1"));
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO solves (session_id, time_ms, scramble, solved_at) VALUES (?, -1, 'R', CURRENT_TIMESTAMP)",
                s.getId())).isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("SQLITE_CONSTRAINT");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO user_settings (user_id, time_precision) VALUES (?, 5)", u.getId()))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("SQLITE_CONSTRAINT");
    }

    @Test void foreignKeysAreEnforcedAndSessionNamesAreUniquePerUser() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO solve_sessions (user_id, name) VALUES (999999, 'Orphan')"))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("SQLITE_CONSTRAINT");
        User u = newUser("unique@iacademy.test");
        sessions.saveAndFlush(new SolveSession(u, "Session 1"));
        assertThatThrownBy(() -> sessions.saveAndFlush(new SolveSession(u, "Session 1")))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("SQLITE_CONSTRAINT");
    }

    @Test void entitiesRoundTripWithDefaultsAndEffectiveTime() {
        User u = newUser("roundtrip@iacademy.test");
        SolveSession s = sessions.save(new SolveSession(u, "Session 1"));
        Solve solve = solves.save(new Solve(s, 10000, "R U", new Date()));
        solve.setPenalty(Penalty.PLUS_TWO);
        solves.save(solve);

        Solve loaded = solves.findByIdAndSessionUserId(solve.getId(), u.getId()).orElseThrow();
        assertThat(loaded.getPenalty()).isEqualTo(Penalty.PLUS_TWO);
        assertThat(loaded.getEffectiveTimeMs()).isEqualTo(12000L);

        UserSettings st = settings.save(new UserSettings(u));
        UserSettings loadedSettings = settings.findById(st.getUserId()).orElseThrow();
        assertThat(loadedSettings.getTimePrecision()).isEqualTo(2);
        assertThat(loadedSettings.isInspectionEnabled()).isFalse();
        assertThat(loadedSettings.getActiveSessionId()).isNull();
    }
}
