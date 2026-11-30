package com.iacademy.cstimer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import tools.jackson.databind.JsonNode;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-29: GET /api/sessions/{id}/stats (and /stats/trend for the graph, HOM-36). Every statistic is null or
// {"timeMs": n, "dnf": false} or {"timeMs": null, "dnf": true}: one shape for the frontend.
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class StatsApiTests extends ApiTestSupport {
    private String alex;
    private String bea;
    private long alexSession;

    @BeforeEach void twoUsers() throws Exception {
        users.deleteAll();
        alex = registerAndLogIn("alex@iacademy.test");
        bea = registerAndLogIn("bea@iacademy.test");
        alexSession = sessionOne("alex@iacademy.test");
    }

    private JsonNode stats(String token, long sessionId) throws Exception {
        return body(call(get("/api/sessions/" + sessionId + "/stats"), token).andExpect(status().isOk()));
    }

    private static void assertTime(JsonNode stat, long ms) {
        assertThat(stat.get("dnf").asBoolean()).isFalse();
        assertThat(stat.get("timeMs").asLong()).isEqualTo(ms);
    }

    @Test void emptySessionHasZeroCountsAndNullStatistics() throws Exception {
        JsonNode s = stats(alex, alexSession);
        assertThat(s.get("count").asInt()).isZero();
        assertThat(s.get("dnfCount").asInt()).isZero();
        assertThat(s.get("single").get("current").isNull()).isTrue();
        assertThat(s.get("single").get("best").isNull()).isTrue();
        assertThat(s.get("mo3").get("current").isNull()).isTrue();
        assertThat(s.get("ao100").get("best").isNull()).isTrue();
        assertThat(s.get("sessionMean").isNull()).isTrue();
        assertThat(s.get("sessionAverage").isNull()).isTrue();
    }

    @Test void handCalculatedValuesForASmallSession() throws Exception {
        // 10.000, 12.000, +2 on 9.000 (= 11.000), 14.000, DNF(8.000)
        addSolves(alex, alexSession, 10_000, 12_000, "PLUS_TWO:9000", 14_000, "DNF:8000");
        JsonNode s = stats(alex, alexSession);
        assertThat(s.get("count").asInt()).isEqualTo(5);
        assertThat(s.get("dnfCount").asInt()).isEqualTo(1);
        assertThat(s.get("single").get("current").get("dnf").asBoolean()).isTrue();     // last solve is the DNF
        assertThat(s.get("single").get("current").get("timeMs").isNull()).isTrue();
        assertTime(s.get("single").get("best"), 10_000);
        assertTime(s.get("single").get("worst"), 14_000);
        // mo3 windows: (10,12,11)=11000, (12,11,14)=12333.33->12333, (11,14,DNF)=DNF
        assertThat(s.get("mo3").get("current").get("dnf").asBoolean()).isTrue();
        assertTime(s.get("mo3").get("best"), 11_000);
        assertThat(s.get("ao100").get("current").isNull()).isTrue();
        // mean of the four times: (10+12+11+14)/4 = 11.75 s
        assertTime(s.get("sessionMean"), 11_750);
        // average of 5: trim ceil(0.25)=1 each side -> drop 10.000 and DNF -> (12+11+14)/3 = 12333.33 -> 12333
        assertTime(s.get("sessionAverage"), 12_333);
    }

    @Test void ao100AppearsAtTheHundredthSolve() throws Exception {
        Object[] times = new Object[100];
        for (int i = 0; i < 100; i++) times[i] = (i + 1) * 1000L; // 1..100 s
        addSolves(alex, alexSession, times);
        JsonNode s = stats(alex, alexSession);
        assertTime(s.get("ao100").get("current"), 50_500); // drop 5 + 5, mean of 6..95 s
        assertTime(s.get("ao100").get("best"), 50_500);
    }

    @Test void responseHasNoAo5OrAo12AnywhereInItsKeys() throws Exception {
        addSolves(alex, alexSession, 10_000, 11_000, 12_000, 13_000, 14_000, 15_000);
        String raw = call(get("/api/sessions/" + alexSession + "/stats"), alex).andReturn().getResponse().getContentAsString();
        List<String> keys = new ArrayList<>();
        collectKeys(json.readTree(raw), keys);
        assertThat(keys).containsOnly("count", "dnfCount", "single", "mo3", "ao100", "sessionMean", "sessionAverage",
                "current", "best", "worst", "timeMs", "dnf");
        assertThat(raw.toLowerCase()).doesNotContain("ao5").doesNotContain("ao12");
    }

    private static void collectKeys(JsonNode node, List<String> keys) {
        if (node.isObject()) {
            for (Iterator<String> it = node.propertyNames().iterator(); it.hasNext(); ) {
                String key = it.next();
                keys.add(key);
                collectKeys(node.get(key), keys);
            }
        }
    }

    @Test void anotherUsersSessionReturns404ForStatsAndTrend() throws Exception {
        addSolves(alex, alexSession, 10_000);
        call(get("/api/sessions/" + alexSession + "/stats"), bea).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Session not found"));
        call(get("/api/sessions/" + alexSession + "/stats/trend"), bea).andExpect(status().isNotFound());
        call(get("/api/sessions/999999/stats"), alex).andExpect(status().isNotFound());
    }

    @Test void noTokenReturns401() throws Exception {
        mvc.perform(get("/api/sessions/" + alexSession + "/stats")).andExpect(status().isUnauthorized());
    }

    @Test void statsFollowPenaltyChangesAndDeletes() throws Exception {
        addSolves(alex, alexSession, 10_000, 12_000, 14_000);
        assertTime(stats(alex, alexSession).get("mo3").get("current"), 12_000);
        long last = body(call(get("/api/sessions/" + alexSession + "/solves?limit=1"), alex)).get(0).get("id").asLong();
        call(patch("/api/solves/" + last).contentType("application/json").content("{\"penalty\":\"PLUS_TWO\"}"), alex)
                .andExpect(status().isOk());
        assertTime(stats(alex, alexSession).get("mo3").get("current"), 12_667); // (10+12+16)/3 = 12.666.. -> 12667
        call(delete("/api/solves/" + last), alex).andExpect(status().isNoContent());
        assertThat(stats(alex, alexSession).get("mo3").get("current").isNull()).isTrue();
    }

    @Test void trendHasOneEntryPerSolveOldestFirst() throws Exception {
        addSolves(alex, alexSession, 10_000, 12_000, "DNF:9000", 14_000, 11_000);
        JsonNode t = body(call(get("/api/sessions/" + alexSession + "/stats/trend"), alex).andExpect(status().isOk()));
        assertThat(t.get("solveIds")).hasSize(5);
        assertThat(t.get("times").get(0).get("timeMs").asLong()).isEqualTo(10_000);
        assertThat(t.get("times").get(2).get("dnf").asBoolean()).isTrue();
        assertThat(t.get("mo3").get(0).isNull()).isTrue();
        assertThat(t.get("mo3").get(1).isNull()).isTrue();
        assertThat(t.get("mo3").get(2).get("dnf").asBoolean()).isTrue();
        assertThat(t.get("mo3").get(4).get("dnf").asBoolean()).isTrue();      // window 3..5 holds the DNF
        assertThat(t.get("ao100").get(4).isNull()).isTrue();
        assertThat(t.has("ao5")).isFalse();
        assertThat(t.has("ao12")).isFalse();
    }

    @Test void endpointsAreDocumentedInSwagger() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/sessions/{sessionId}/stats'].get").exists())
                .andExpect(jsonPath("$.paths['/api/sessions/{sessionId}/stats/trend'].get").exists());
    }
}
