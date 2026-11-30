package com.iacademy.cstimer;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.JsonNode;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-37: export (CSV/JSON) and import (multipart file or body).
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class TransferApiTests extends ApiTestSupport {
    private static final String TRICKY = "lockup, \"bad\" PLL\nsecond line";
    private String alex;
    private String bea;
    private long alexSession;
    private long beaSession;

    @BeforeEach void twoUsers() throws Exception {
        users.deleteAll();
        alex = registerAndLogIn("alex@iacademy.test");
        bea = registerAndLogIn("bea@iacademy.test");
        alexSession = sessionOne("alex@iacademy.test");
        beaSession = sessionOne("bea@iacademy.test");
    }

    private void addVariedSolves() throws Exception {
        addSolves(alex, alexSession, 10_000, "PLUS_TWO:11000", 12_345, "DNF:9000", 13_000);
        long first = body(call(get("/api/sessions/" + alexSession + "/solves?limit=500"), alex)).get(4).get("id").asLong();
        call(patch("/api/solves/" + first).contentType("application/json")
                .content(json.writeValueAsString(Map.of("comment", TRICKY))), alex).andExpect(status().isOk());
        long second = body(call(get("/api/sessions/" + alexSession + "/solves?limit=500"), alex)).get(3).get("id").asLong();
        call(patch("/api/solves/" + second).contentType("application/json").content("{\"comment\":\"=SUM(A1:A9)\"}"), alex)
                .andExpect(status().isOk());
    }

    private long newSession(String token, String name) throws Exception {
        return body(call(post("/api/sessions").contentType("application/json").content("{\"name\":\"" + name + "\"}"), token)
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private byte[] export(long sessionId, String format) throws Exception {
        return call(get("/api/sessions/" + sessionId + "/export?format=" + format), alex).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
    }

    private JsonNode importFile(String token, long sessionId, String name, byte[] content) throws Exception {
        return body(call(multipart("/api/sessions/" + sessionId + "/import")
                .file(new MockMultipartFile("file", name, "application/octet-stream", content)), token)
                .andExpect(status().isOk()));
    }

    /** The solves of a session without ids and session ids, oldest first, for comparing. */
    private List<Map<String, Object>> comparable(long sessionId) {
        return jdbc.queryForList("SELECT time_ms, penalty, scramble, comment, solved_at FROM solves "
                + "WHERE session_id = ? ORDER BY solved_at, id", sessionId);
    }

    private String stats(long sessionId) throws Exception {
        return call(get("/api/sessions/" + sessionId + "/stats"), alex).andReturn().getResponse().getContentAsString();
    }

    @Test void csvExportHasTheHeaderAndQuotedProtectedCells() throws Exception {
        addVariedSolves();
        var response = call(get("/api/sessions/" + alexSession + "/export?format=csv"), alex).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".csv")))
                .andReturn().getResponse();
        String csv = new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿solve_no,time_ms,penalty,effective_time_ms,scramble,comment,solved_at\r\n");
        assertThat(csv).contains("1,10000,NONE,10000,R U R' U',\"lockup");
        assertThat(csv).contains("3,12345,NONE,12345,R U R' U',,2026-11-01T08:00:02Z");
        assertThat(csv).contains("2,11000,PLUS_TWO,13000,");
        assertThat(csv).contains("4,9000,DNF,,");
        assertThat(csv).contains("\"lockup, \"\"bad\"\" PLL\nsecond line\"");
        assertThat(csv).contains(",'=SUM(A1:A9),");
        assertThat(csv.toLowerCase()).doesNotContain("ao5").doesNotContain("ao12");
    }

    @Test void csvRoundTripGivesIdenticalSolvesAndStats() throws Exception {
        addVariedSolves();
        long copy = newSession(alex, "Copy");
        JsonNode result = importFile(alex, copy, "backup.csv", export(alexSession, "csv"));
        assertThat(result.get("imported").asInt()).isEqualTo(5);
        assertThat(result.get("skipped").asInt()).isZero();
        assertThat(comparable(copy)).isEqualTo(comparable(alexSession));
        assertThat(stats(copy)).isEqualTo(stats(alexSession));
    }

    @Test void jsonRoundTripGivesIdenticalSolvesAndStats() throws Exception {
        addVariedSolves();
        byte[] file = export(alexSession, "json");
        JsonNode exported = json.readTree(file);
        assertThat(exported.get("session").asText()).isEqualTo("Session 1");
        assertThat(exported.get("solves")).hasSize(5);
        assertThat(exported.get("solves").get(3).get("effectiveTimeMs").isNull()).isTrue();
        long copy = newSession(alex, "Copy");
        assertThat(importFile(alex, copy, "backup.json", file).get("imported").asInt()).isEqualTo(5);
        assertThat(comparable(copy)).isEqualTo(comparable(alexSession));
        assertThat(stats(copy)).isEqualTo(stats(alexSession));
    }

    @Test void jsonBodyImportWorksWithoutAFile() throws Exception {
        call(post("/api/sessions/" + alexSession + "/import").contentType("application/json")
                .content("[{\"timeMs\":12000,\"scramble\":\"R U\"},{\"timeMs\":13000,\"scramble\":\"F\",\"penalty\":\"DNF\"}]"), alex)
                .andExpect(status().isOk()).andExpect(jsonPath("$.imported").value(2));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, alexSession)).isEqualTo(2);
    }

    @Test void badRowsAreSkippedCountedAndExplained() throws Exception {
        String csv = "time_ms,penalty,scramble,comment,solved_at\n"
                + "12000,NONE,R U,,2026-11-01T08:00:00Z\n"   // ok
                + "abc,NONE,R U,,\n"                           // bad time
                + "0,NONE,R U,,\n"                             // time below 1
                + "12000,PLUS_THREE,R U,,\n"                   // unknown penalty
                + "12000,NONE,,,\n"                            // no scramble
                + "12000,NONE,R U,,yesterday\n"                // bad date
                + "12000,DNF,R U," + "x".repeat(256) + ",\n"   // comment too long
                + "13000,,F2,fine,\n";                         // ok, blank penalty means NONE
        JsonNode result = importFile(alex, alexSession, "solves.csv", csv.getBytes(StandardCharsets.UTF_8));
        assertThat(result.get("imported").asInt()).isEqualTo(2);
        assertThat(result.get("skipped").asInt()).isEqualTo(6);
        assertThat(result.get("errors")).hasSize(6);
        assertThat(result.get("errors").get(0).asText()).startsWith("Row 3:");
        assertThat(result.get("errors").get(2).asText()).contains("PLUS_THREE");
        assertThat(jdbc.queryForList("SELECT penalty FROM solves WHERE session_id = ? ORDER BY time_ms", String.class, alexSession))
                .containsExactly("NONE", "NONE");
    }

    @Test void unreadableFilesAre400AndSaveNothing() throws Exception {
        for (String[] file : new String[][] {
                {"x.csv", "time,scramble\n1,R"},          // header without time_ms
                {"x.csv", "time_ms,scramble\n\"12000,R"}, // unclosed quote
                {"x.json", "{not json"},
                {"x.json", "{\"solves\": 5}"},
                {"x.csv", "   "}}) {
            call(multipart("/api/sessions/" + alexSession + "/import")
                    .file(new MockMultipartFile("file", file[0], "text/plain", file[1].getBytes(StandardCharsets.UTF_8))), alex)
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class)).isZero();
    }

    @Test void moreThanTenThousandRowsIs400() throws Exception {
        StringBuilder csv = new StringBuilder("time_ms,scramble\n");
        for (int i = 0; i < 10_001; i++) csv.append("12000,R\n");
        call(multipart("/api/sessions/" + alexSession + "/import")
                .file(new MockMultipartFile("file", "big.csv", "text/csv", csv.toString().getBytes(StandardCharsets.UTF_8))), alex)
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves", Integer.class)).isZero();
    }

    @Test void tenThousandRowsImportInAFewSeconds() throws Exception {
        StringBuilder csv = new StringBuilder("time_ms,penalty,scramble,comment,solved_at\n");
        for (int i = 0; i < 10_000; i++) {
            csv.append(8000 + i).append(i % 50 == 0 ? ",DNF," : ",NONE,").append("R U R' U' F2 D L2,")
                    .append(i % 7 == 0 ? "note " + i : "").append(',')
                    .append(java.time.Instant.parse("2026-01-01T00:00:00Z").plusSeconds(i)).append('\n');
        }
        long start = System.nanoTime();
        JsonNode result = importFile(alex, alexSession, "big.csv", csv.toString().getBytes(StandardCharsets.UTF_8));
        long millis = (System.nanoTime() - start) / 1_000_000;
        assertThat(result.get("imported").asInt()).isEqualTo(10_000);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, alexSession))
                .isEqualTo(10_000);
        assertThat(millis).as("import time in ms").isLessThan(10_000);
    }

    @Test void anotherUsersSessionReturns404ForExportAndImport() throws Exception {
        addSolves(bea, beaSession, 10_000);
        call(get("/api/sessions/" + beaSession + "/export?format=csv"), alex).andExpect(status().isNotFound());
        call(get("/api/sessions/" + beaSession + "/export?format=json"), alex).andExpect(status().isNotFound());
        call(multipart("/api/sessions/" + beaSession + "/import")
                .file(new MockMultipartFile("file", "x.csv", "text/csv", "time_ms,scramble\n12000,R\n".getBytes())), alex)
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solves WHERE session_id = ?", Integer.class, beaSession)).isEqualTo(1);
    }

    @Test void unknownFormatIs400() throws Exception {
        call(get("/api/sessions/" + alexSession + "/export?format=xlsx"), alex).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("format must be csv or json"));
    }
}
