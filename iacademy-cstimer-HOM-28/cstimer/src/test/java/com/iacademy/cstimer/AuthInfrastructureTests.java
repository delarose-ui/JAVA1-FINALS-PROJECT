package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import com.iacademy.cstimer.entity.Authority;
import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.repository.UserRepository;
import com.iacademy.cstimer.service.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// These verify the account and security infrastructure: register, login, JWT, profile, password, Swagger, CORS.
// The tests run on a temporary SQLite file, created from schema.sql exactly like the real app.
@SpringBootTest(properties = "app.demo.enabled=false")
@AutoConfigureMockMvc
class AuthInfrastructureTests {
    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("cstimer-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + file.toString().replace('\\', '/') + "?foreign_keys=on");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;
    @Value("${spring.jwt.secret}") String secret;
    User alex;
    String token;

    @BeforeEach void setup() {
        SecurityContextHolder.clearContext();
        users.deleteAll();
        alex = user("alex@iacademy.test");
        token = jwt.generateToken(Map.of(), alex);
    }
    private User user(String email) {
        User u = new User(); u.setFirstName("Test"); u.setLastName("Cuber"); u.setEmail(email);
        u.setPassword(passwords.encode("Classroom123!"));
        u.setAuthorities(new ArrayList<>(List.of(new Authority("ROLE_USER"))));
        return users.save(u);
    }
    private String bearer() { return "Bearer " + token; }

    @Test void loginAndProfileWorkWithoutExposingPassword() throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"ALEX@iacademy.test\",\"password\":\"Classroom123!\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty()).andReturn();
        String loginToken = json.readTree(result.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + loginToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(alex.getEmail()))
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.todos").doesNotExist());
    }
    @Test void incorrectCredentialsReturn401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"alex@iacademy.test\",\"password\":\"Incorrect123!\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }
    @Test void registrationNeverAcceptsAdminRoleAndHashesPasswords() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                {"firstName":"New","lastName":"Cuber","email":"NEW@iacademy.test","password":"Classroom123!",
                 "authorities":[{"authority":"ROLE_ADMIN"}]}
                """)).andExpect(status().isCreated());
        User newUser = users.findByEmail("new@iacademy.test").orElseThrow();
        assertThat(newUser.getAuthorities()).extracting(a -> a.getAuthority()).containsExactly("ROLE_USER");
        assertThat(newUser.getPassword()).isNotEqualTo("Classroom123!");
        assertThat(passwords.matches("Classroom123!", newUser.getPassword())).isTrue();
        mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                {"firstName":"New","lastName":"Cuber","email":"new@iacademy.test","password":"Classroom123!"}
                """)).andExpect(status().isConflict());
    }
    @Test void firstRegisteredUserIsNotAdmin() throws Exception {
        users.deleteAll();
        mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                {"firstName":"First","lastName":"Cuber","email":"first@iacademy.test","password":"Classroom123!"}
                """)).andExpect(status().isCreated());
        User first = users.findByEmail("first@iacademy.test").orElseThrow();
        assertThat(first.getAuthorities()).extracting(a -> a.getAuthority()).containsExactly("ROLE_USER");
    }
    @Test void missingMalformedExpiredAndTamperedTokensReturn401() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        for (String header : List.of("Bearer garbage", "Bearer ", "Basic anything", "Bearer " + token + "broken")) {
            mvc.perform(get("/api/users/me").header("Authorization", header))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        }
        String expired = Jwts.builder().issuer("iacademy-cstimer").subject(alex.getEmail())
                .claim("version", 0).claim("uid", alex.getId()).expiration(new Date(System.currentTimeMillis() - 60000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret))).compact();
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }
    @Test void profileValidationRejectsBadInput() throws Exception {
        mvc.perform(put("/api/users/me").header("Authorization", bearer()).contentType("application/json")
                .content("{\"firstName\":\"\",\"lastName\":\"Cuber\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.firstName").exists());
        mvc.perform(put("/api/users/me").header("Authorization", bearer()).contentType("application/json")
                .content("{\"firstName\":\"" + "x".repeat(31) + "\",\"lastName\":\"Cuber\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/users/me").header("Authorization", bearer()).contentType("application/json").content("{"))
                .andExpect(status().isBadRequest());
    }
    @Test void updatingProfileTrimsNamesAndKeepsEmailPasswordAndRoles() throws Exception {
        String passwordBefore = users.findByEmail("alex@iacademy.test").orElseThrow().getPassword();
        mvc.perform(put("/api/users/me").header("Authorization", bearer()).contentType("application/json")
                .content("{\"firstName\":\"  Alexa  \",\"lastName\":\" Santos \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.firstName").value("Alexa")).andExpect(jsonPath("$.lastName").value("Santos"))
                .andExpect(jsonPath("$.email").value("alex@iacademy.test"));
        User saved = users.findByEmail("alex@iacademy.test").orElseThrow();
        assertThat(saved.getFirstName()).isEqualTo("Alexa");
        assertThat(saved.getLastName()).isEqualTo("Santos");
        assertThat(saved.getPassword()).isEqualTo(passwordBefore);
        assertThat(saved.getAuthorities()).extracting(a -> a.getAuthority()).containsExactly("ROLE_USER");
    }
    @Test void changingPasswordInvalidatesExistingTokens() throws Exception {
        mvc.perform(put("/api/users/me/password").header("Authorization", bearer()).contentType("application/json")
                .content("{\"oldPassword\":\"Classroom123!\",\"newPassword\":\"NewPassword123!\",\"newPassword2\":\"NewPassword123!\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/users/me").header("Authorization", bearer())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"alex@iacademy.test\",\"password\":\"Classroom123!\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"alex@iacademy.test\",\"password\":\"NewPassword123!\"}"))
                .andExpect(status().isOk());
    }
    @Test void deletionAndReregistrationDoNotReviveOldTokens() throws Exception {
        users.deleteById(alex.getId());
        mvc.perform(get("/api/users/me").header("Authorization", bearer())).andExpect(status().isUnauthorized());
        user("alex@iacademy.test");
        mvc.perform(get("/api/users/me").header("Authorization", bearer())).andExpect(status().isUnauthorized());
    }
    @Test void profileExposesOnlyIdNamesAndEmail() throws Exception {
        var result = mvc.perform(get("/api/users/me").header("Authorization", bearer()))
                .andExpect(status().isOk()).andReturn();
        var node = json.readTree(result.getResponse().getContentAsString());
        assertThat(node.size()).isEqualTo(4);
        for (String field : List.of("id", "firstName", "lastName", "email")) assertThat(node.has(field)).isTrue();
        assertThat(node.get("id").asLong()).isEqualTo(alex.getId());
    }
    @Test void todoAndAdminRoutesNoLongerExist() throws Exception {
        mvc.perform(get("/api/todos").header("Authorization", bearer())).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/admin/users").header("Authorization", bearer())).andExpect(status().is4xxClientError());
    }
    @Test void tablesComeFromSchemaSqlAndForeignKeysAreEnforced() {
        List<String> tables = jdbc.queryForList("SELECT name FROM sqlite_master WHERE type = 'table'", String.class);
        assertThat(tables).contains("users", "user_authorities");
        assertThat(jdbc.queryForObject("PRAGMA foreign_keys", Integer.class)).isEqualTo(1);
    }
    @Test void registeredUserIsStoredInTheSqliteFileWithTimestamps() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                {"firstName":"Stored","lastName":"Cuber","email":"stored@iacademy.test","password":"Classroom123!"}
                """)).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email = 'stored@iacademy.test'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT created_at FROM users WHERE email = 'stored@iacademy.test'", String.class)).isNotNull();
        assertThat(jdbc.queryForObject(
                "SELECT token_version FROM users WHERE email = 'stored@iacademy.test'", Integer.class)).isZero();
    }
    @Test void deletingAUserLeavesNoOrphanAuthorityRows() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_authorities", Integer.class)).isEqualTo(1);
        users.deleteAll();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_authorities", Integer.class)).isZero();
    }
    @Test void swaggerDefinitionIsPublicAndDescribesTheApi() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/users/me']").exists())
                .andExpect(jsonPath("$.paths['/api/todos']").doesNotExist())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists());
    }
    @Test void localFrontendCorsPreflightWorks() throws Exception {
        mvc.perform(options("/api/users/me").header("Origin", "http://localhost:3000")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }
}
