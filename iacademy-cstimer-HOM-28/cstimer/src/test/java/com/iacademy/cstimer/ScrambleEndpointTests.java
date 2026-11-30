package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import com.iacademy.cstimer.cube.Cube;
import com.iacademy.cstimer.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-20: GET /api/scrambles/3x3 over HTTP, with the real security filter chain and error format.
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class ScrambleEndpointTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-scramble-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ObjectMapper json;

    private String token;

    @BeforeEach void registerAndLogIn() throws Exception {
        users.deleteAll();
        mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                {"firstName":"Scram","lastName":"Bler","email":"scram@iacademy.test","password":"Classroom123!"}
                """)).andExpect(status().isCreated());
        var result = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"scram@iacademy.test\",\"password\":\"Classroom123!\"}"))
                .andExpect(status().isOk()).andReturn();
        token = json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private ResultActions authGet(String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    @Test void authenticatedCallReturnsAScrambleAndItsFacelets() throws Exception {
        JsonNode response = body(authGet("/api/scrambles/3x3").andExpect(status().isOk())
                .andExpect(jsonPath("$.scramble").isString()).andExpect(jsonPath("$.facelets").isString()));
        String scramble = response.get("scramble").asText();
        String facelets = response.get("facelets").asText();

        assertThat(scramble.split(" ")).hasSize(20);                 // default length
        assertThat(scramble).matches("^[URFDLB][2']?( [URFDLB][2']?)*$");
        assertThat(facelets).hasSize(54);
        assertThat(facelets).isEqualTo(Cube.solved().apply(scramble).toFaceletString());
        assertThatCode(() -> Cube.fromFaceletString(facelets)).doesNotThrowAnyException();
    }

    @Test void lengthParameterSelectsTheNumberOfMoves() throws Exception {
        for (int length : new int[] {15, 22, 30}) {
            JsonNode response = body(authGet("/api/scrambles/3x3?length=" + length).andExpect(status().isOk()));
            assertThat(response.get("scramble").asText().split(" ")).hasSize(length);
        }
    }

    @Test void eachCallReturnsADifferentScramble() throws Exception {
        String first = body(authGet("/api/scrambles/3x3").andExpect(status().isOk())).get("scramble").asText();
        String second = body(authGet("/api/scrambles/3x3").andExpect(status().isOk())).get("scramble").asText();
        assertThat(first).isNotEqualTo(second);
    }

    @Test void missingOrInvalidTokenReturns401() throws Exception {
        mvc.perform(get("/api/scrambles/3x3")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/scrambles/3x3").header("Authorization", "Bearer garbage"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    @Test void lengthOutsideTheRangeReturns400InTheStartersErrorFormat() throws Exception {
        for (String length : new String[] {"99", "14", "31", "0", "-5"}) {
            authGet("/api/scrambles/3x3?length=" + length).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("length must be between 15 and 30"))
                    .andExpect(jsonPath("$.timeStamp").isNumber())
                    .andExpect(jsonPath("$.scramble").doesNotExist());
        }
    }

    @Test void nonNumericLengthReturns400() throws Exception {
        authGet("/api/scrambles/3x3?length=abc").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test void endpointIsDocumentedInSwagger() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/scrambles/3x3'].get").exists())
                .andExpect(jsonPath("$.paths['/api/scrambles/3x3'].get.parameters[0].name").value("length"));
    }

    // ---- HOM-44 ----

    @Autowired com.iacademy.cstimer.scramble.twophase.RandomStateScrambler randomState;

    @Test void randomStateModeReturnsARandomStateScrambleOnceTheSolverIsReady() throws Exception {
        randomState.awaitReady();
        JsonNode response = body(authGet("/api/scrambles/3x3?mode=random-state").andExpect(status().isOk()));
        assertThat(response.get("mode").asText()).isEqualTo("random-state");
        String scramble = response.get("scramble").asText();
        assertThat(scramble.split(" ").length).isLessThanOrEqualTo(25);
        assertThat(response.get("facelets").asText()).isEqualTo(Cube.solved().apply(scramble).toFaceletString());
    }

    @Test void defaultModeIsRandomMoveAndUnknownModeIs400() throws Exception {
        authGet("/api/scrambles/3x3").andExpect(status().isOk()).andExpect(jsonPath("$.mode").value("random-move"));
        authGet("/api/scrambles/3x3?mode=nope").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("mode must be random-move or random-state"));
    }
}
