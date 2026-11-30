package com.iacademy.cstimer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HOM-40: the cross-cutting backend checks. The per-endpoint ownership, validation and cascade tests live with their
 * tickets (SessionsApiTests, SolvesApiTests, SolveManagementApiTests, StatsApiTests, SettingsApiTests,
 * TransferApiTests); this class covers the auth flow, 401 on every protected route, ownership across all routes in one
 * place, cascades when a user is deleted, and the error format of validation failures.
 */
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class CrossCuttingApiTests extends ApiTestSupport {
    private String alex;
    private String bea;
    private long alexSession;
    private long alexSolve;

    @BeforeEach void twoUsers() throws Exception {
        users.deleteAll();
        alex = registerAndLogIn("alex@iacademy.test");
        bea = registerAndLogIn("bea@iacademy.test");
        alexSession = sessionOne("alex@iacademy.test");
        alexSolve = addSolve(alex, alexSession, 12_000, "NONE", null);
    }

    private MockHttpServletRequestBuilder[] protectedRoutes(long sessionId, long solveId) {
        return new MockHttpServletRequestBuilder[] {
                get("/api/users/me"),
                get("/api/scrambles/3x3"),
                get("/api/sessions"),
                post("/api/sessions").contentType("application/json").content("{\"name\":\"X\"}"),
                put("/api/sessions/" + sessionId).contentType("application/json").content("{\"name\":\"X\"}"),
                delete("/api/sessions/" + sessionId),
                get("/api/sessions/" + sessionId + "/solves"),
                post("/api/sessions/" + sessionId + "/solves").contentType("application/json").content("{\"timeMs\":1,\"scramble\":\"R\"}"),
                delete("/api/sessions/" + sessionId + "/solves"),
                patch("/api/solves/" + solveId).contentType("application/json").content("{\"penalty\":\"DNF\"}"),
                delete("/api/solves/" + solveId),
                get("/api/sessions/" + sessionId + "/stats"),
                get("/api/sessions/" + sessionId + "/stats/trend"),
                get("/api/sessions/" + sessionId + "/export?format=csv"),
                post("/api/sessions/" + sessionId + "/import").contentType("application/json").content("[]"),
                get("/api/settings"),
                put("/api/settings").contentType("application/json")
                        .content("{\"inspectionEnabled\":true,\"hideTimeWhileRunning\":true,\"timePrecision\":3,\"activeSessionId\":" + sessionId + "}"),
        };
    }

    @Test void everyProtectedRouteReturns401WithoutAToken() throws Exception {
        for (var route : protectedRoutes(alexSession, alexSolve)) {
            mvc.perform(route).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class)).isEqualTo(1);
    }

    @Test void wrongPasswordIs401AndRegisterCreatesSessionAndSettings() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"alex@iacademy.test\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Invalid email or password"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions s JOIN users u ON u.id = s.user_id "
                + "WHERE u.email = 'bea@iacademy.test' AND s.name = 'Session 1'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_settings", Integer.class)).isEqualTo(2);
    }

    @Test void anotherUserGets404OnEveryRouteThatNamesAliceSessionOrSolve() throws Exception {
        int checked = 0;
        for (var route : protectedRoutes(alexSession, alexSolve)) {
            var request = route.buildRequest(new org.springframework.mock.web.MockServletContext());
            String uri = request.getRequestURI();
            boolean namesAlexData = uri.startsWith("/api/sessions/" + alexSession + "/") || uri.equals("/api/sessions/" + alexSession)
                    || uri.equals("/api/solves/" + alexSolve)
                    || (uri.equals("/api/settings") && request.getMethod().equals("PUT")); // sets Alex's session active
            if (namesAlexData) {
                call(route, bea).andExpect(status().isNotFound());
                checked++;
            }
        }
        assertThat(checked).isEqualTo(12);
        call(multipart("/api/sessions/" + alexSession + "/import")
                .file(new MockMultipartFile("file", "x.csv", "text/csv", "time_ms,scramble\n1000,R\n".getBytes())), bea)
                .andExpect(status().isNotFound());
        // Alex's data is untouched.
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, alexSession)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT penalty FROM solves WHERE id = ?", String.class, alexSolve)).isEqualTo("NONE");
        assertThat(jdbc.queryForObject("SELECT name FROM solve_sessions WHERE id = ?", String.class, alexSession)).isEqualTo("Session 1");
    }

    @Test void deletingAUserDeletesTheirSessionsSolvesSettingsAndAuthoritiesOnly() throws Exception {
        long beaSession = sessionOne("bea@iacademy.test");
        addSolve(bea, beaSession, 9_000, "NONE", null);
        users.delete(users.findByEmail("alex@iacademy.test").orElseThrow());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solve_sessions", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_settings", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_authorities", Integer.class)).isEqualTo(1);
        // Alex's token no longer works.
        call(get("/api/sessions"), alex).andExpect(status().isUnauthorized());
    }

    @Test void deletingASessionDeletesItsSolvesAndKeepsTheSettingsRow() throws Exception {
        long second = body(call(post("/api/sessions").contentType("application/json").content("{\"name\":\"Two\"}"), alex))
                .get("id").asLong();
        addSolve(alex, second, 9_000, "NONE", null);
        call(delete("/api/sessions/" + alexSession), alex).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, alexSession)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, second)).isEqualTo(1);
        call(get("/api/settings"), alex).andExpect(jsonPath("$.activeSessionId").value(second));
    }

    @Test void validationErrorsUseTheStartersErrorFormat() throws Exception {
        String[][] cases = {
                {"{\"timeMs\":0,\"scramble\":\"R\"}", "timeMs"},
                {"{\"timeMs\":86400001,\"scramble\":\"R\"}", "timeMs"},
                {"{\"timeMs\":1000,\"scramble\":\"R\",\"comment\":\"" + "c".repeat(256) + "\"}", "comment"},
                {"{\"timeMs\":1000,\"scramble\":\"  \"}", "scramble"},
        };
        for (String[] c : cases) {
            call(post("/api/sessions/" + alexSession + "/solves").contentType("application/json").content(c[0]), alex)
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("Check the request fields"))
                    .andExpect(jsonPath("$.timeStamp").isNumber())
                    .andExpect(jsonPath("$.fieldErrors." + c[1]).exists());
        }
        call(post("/api/sessions/" + alexSession + "/solves").contentType("application/json")
                .content("{\"timeMs\":1000,\"scramble\":\"R\",\"penalty\":\"PLUS_THREE\"}"), alex)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Invalid request body or parameter"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class)).isEqualTo(1);
    }

    @Test void statsJsonNeverMentionsAo5OrAo12() throws Exception {
        for (int i = 0; i < 12; i++) addSolve(alex, alexSession, 10_000 + i * 100, "NONE", null);
        String stats = call(get("/api/sessions/" + alexSession + "/stats"), alex).andReturn().getResponse().getContentAsString();
        String trend = call(get("/api/sessions/" + alexSession + "/stats/trend"), alex).andReturn().getResponse().getContentAsString();
        String docs = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        for (String text : new String[] {stats, trend}) {
            assertThat(text.toLowerCase()).doesNotContain("ao5").doesNotContain("ao12");
        }
        assertThat(docs).doesNotContain("\"ao5\"").doesNotContain("\"ao12\"");
    }
}
