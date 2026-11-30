package com.iacademy.cstimer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HOM-32: GET/PUT /api/settings.
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class SettingsApiTests extends ApiTestSupport {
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

    private String settingsJson(boolean inspection, boolean hide, Object precision, Object active) {
        return "{\"inspectionEnabled\":" + inspection + ",\"hideTimeWhileRunning\":" + hide
                + ",\"timePrecision\":" + precision + ",\"activeSessionId\":" + active + "}";
    }

    @Test void newAccountGetsTheDefaults() throws Exception {
        call(get("/api/settings"), alex).andExpect(status().isOk())
                .andExpect(jsonPath("$.inspectionEnabled").value(false))
                .andExpect(jsonPath("$.hideTimeWhileRunning").value(false))
                .andExpect(jsonPath("$.timePrecision").value(2))
                .andExpect(jsonPath("$.activeSessionId").value(alexSession));
    }

    @Test void putSavesEveryFieldAndGetReturnsIt() throws Exception {
        long second = body(call(post("/api/sessions").contentType("application/json").content("{\"name\":\"OH\"}"), alex))
                .get("id").asLong();
        call(put("/api/settings").contentType("application/json").content(settingsJson(true, true, 3, second)), alex)
                .andExpect(status().isOk()).andExpect(jsonPath("$.timePrecision").value(3))
                .andExpect(jsonPath("$.activeSessionId").value(second));
        call(get("/api/settings"), alex)
                .andExpect(jsonPath("$.inspectionEnabled").value(true))
                .andExpect(jsonPath("$.hideTimeWhileRunning").value(true))
                .andExpect(jsonPath("$.timePrecision").value(3))
                .andExpect(jsonPath("$.activeSessionId").value(second));
        assertThat(jdbc.queryForMap("SELECT inspection_enabled, time_precision, active_session_id FROM user_settings "
                + "WHERE user_id = (SELECT id FROM users WHERE email='alex@iacademy.test')"))
                .containsEntry("time_precision", 3);
    }

    @Test void settingsSurviveLoggingInAgain() throws Exception {
        call(put("/api/settings").contentType("application/json").content(settingsJson(true, false, 3, alexSession)), alex)
                .andExpect(status().isOk());
        String again = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"alex@iacademy.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(again).get("token").asText();
        call(get("/api/settings"), token).andExpect(jsonPath("$.inspectionEnabled").value(true))
                .andExpect(jsonPath("$.timePrecision").value(3));
    }

    @Test void precisionOtherThanTwoOrThreeIs400() throws Exception {
        for (Object precision : new Object[] {1, 4, 0, -2, "null"}) {
            call(put("/api/settings").contentType("application/json").content(settingsJson(false, false, precision, "null")), alex)
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.timePrecision").exists());
        }
        call(get("/api/settings"), alex).andExpect(jsonPath("$.timePrecision").value(2));
    }

    @Test void missingFieldsAre400() throws Exception {
        call(put("/api/settings").contentType("application/json").content("{\"timePrecision\":3}"), alex)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.inspectionEnabled").exists())
                .andExpect(jsonPath("$.fieldErrors.hideTimeWhileRunning").exists());
    }

    @Test void anotherUsersSessionCannotBeMadeActive() throws Exception {
        call(put("/api/settings").contentType("application/json").content(settingsJson(true, true, 3, beaSession)), alex)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Session not found"));
        // Nothing changed, not even the valid fields.
        call(get("/api/settings"), alex).andExpect(jsonPath("$.inspectionEnabled").value(false))
                .andExpect(jsonPath("$.activeSessionId").value(alexSession));
    }

    @Test void activeSessionCanBeCleared() throws Exception {
        call(put("/api/settings").contentType("application/json").content(settingsJson(false, false, 2, "null")), alex)
                .andExpect(status().isOk()).andExpect(jsonPath("$.activeSessionId").isEmpty());
    }

    @Test void missingRowIsCreatedWithDefaultsOnFirstGet() throws Exception {
        jdbc.update("DELETE FROM user_settings WHERE user_id = (SELECT id FROM users WHERE email='alex@iacademy.test')");
        call(get("/api/settings"), alex).andExpect(status().isOk())
                .andExpect(jsonPath("$.timePrecision").value(2))
                .andExpect(jsonPath("$.activeSessionId").value(alexSession));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_settings", Integer.class)).isEqualTo(2);
    }

    @Test void noTokenReturns401() throws Exception {
        mvc.perform(get("/api/settings")).andExpect(status().isUnauthorized());
    }
}
