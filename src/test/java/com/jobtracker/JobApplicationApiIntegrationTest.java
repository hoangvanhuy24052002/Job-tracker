package com.jobtracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end API tests against a real PostgreSQL started by Testcontainers (Docker must be running).
 */
@SpringBootTest(properties = "app.jwt.secret=" + TestSecrets.JWT_SECRET)
@AutoConfigureMockMvc
@Testcontainers
class JobApplicationApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    // ---------- authentication ----------

    @Test
    void requestWithoutToken_isRejected() throws Exception {
        mvc.perform(get("/api/applications")).andExpect(status().isUnauthorized());
    }

    @Test
    void requestWithInvalidToken_isRejected() throws Exception {
        mvc.perform(get("/api/applications").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registeringSameEmailTwice_returnsConflict() throws Exception {
        String email = uniqueEmail();
        register(email);

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", "password123"))))
                .andExpect(status().isConflict());
    }

    @Test
    void loginWithWrongPassword_returnsUnauthorized() throws Exception {
        String email = uniqueEmail();
        register(email);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_returnsTheSignedInUser() throws Exception {
        String token = registerAndLogin();

        mvc.perform(get("/api/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.email").exists());
    }

    @Test
    void me_withoutToken_isRejected() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    // ---------- web app ----------

    @Test
    void webApp_isServedWithoutToken() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Job Tracker")));
        mvc.perform(get("/app.js")).andExpect(status().isOk());
        mvc.perform(get("/app.css")).andExpect(status().isOk());
    }

    // ---------- CRUD ----------

    @Test
    void owner_canCreateReadUpdateAndDelete() throws Exception {
        String token = registerAndLogin();
        long id = createApplication(token, "Acme", "APPLIED");

        mvc.perform(get("/api/applications/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company").value("Acme"))
                .andExpect(jsonPath("$.status").value("APPLIED"));

        mvc.perform(put("/api/applications/{id}", id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(applicationBody("Acme", "INTERVIEW"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"));

        mvc.perform(delete("/api/applications/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/applications/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    // ---------- access by the wrong user ----------

    @Test
    void otherUser_cannotSeeOrChangeSomeoneElsesApplication() throws Exception {
        String alice = registerAndLogin();
        String bob = registerAndLogin();
        long aliceAppId = createApplication(alice, "Alice Corp", "APPLIED");

        mvc.perform(get("/api/applications/{id}", aliceAppId).header("Authorization", bearer(bob)))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/applications/{id}", aliceAppId).header("Authorization", bearer(bob))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(applicationBody("Hacked", "REJECTED"))))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/applications/{id}", aliceAppId).header("Authorization", bearer(bob)))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/applications/{id}/notes", aliceAppId).header("Authorization", bearer(bob)))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/applications/{id}/notes", aliceAppId).header("Authorization", bearer(bob))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("content", "sneaky note"))))
                .andExpect(status().isNotFound());

        // Alice's data is untouched
        mvc.perform(get("/api/applications/{id}", aliceAppId).header("Authorization", bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company").value("Alice Corp"))
                .andExpect(jsonPath("$.status").value("APPLIED"));
    }

    @Test
    void list_onlyReturnsOwnApplications() throws Exception {
        String alice = registerAndLogin();
        String bob = registerAndLogin();
        createApplication(alice, "A1", "APPLIED");
        createApplication(alice, "A2", "APPLIED");
        createApplication(bob, "B1", "APPLIED");

        mvc.perform(get("/api/applications").header("Authorization", bearer(bob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].company").value("B1"));
    }

    // ---------- filtering, paging, validation ----------

    @Test
    void list_supportsStatusFilterAndPagination() throws Exception {
        String token = registerAndLogin();
        createApplication(token, "One", "APPLIED");
        createApplication(token, "Two", "APPLIED");
        createApplication(token, "Three", "INTERVIEW");

        mvc.perform(get("/api/applications").param("status", "INTERVIEW").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].company").value("Three"));

        mvc.perform(get("/api/applications").param("size", "1").param("page", "1")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void invalidStatusParameter_returnsBadRequest() throws Exception {
        String token = registerAndLogin();

        mvc.perform(get("/api/applications").param("status", "DREAMING").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidBody_returnsFieldErrors() throws Exception {
        String token = registerAndLogin();
        Map<String, Object> body = applicationBody("", "APPLIED");
        body.put("jobUrl", "not a url");

        mvc.perform(post("/api/applications").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.company").exists())
                .andExpect(jsonPath("$.errors.jobUrl").exists());
    }

    // ---------- notes ----------

    @Test
    void notes_canBeAddedListedAndDeleted() throws Exception {
        String token = registerAndLogin();
        long appId = createApplication(token, "Acme", "INTERVIEW");

        String created = mvc.perform(post("/api/applications/{id}/notes", appId).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("content", "Phone screen went well"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long noteId = ((Number) JsonPath.read(created, "$.id")).longValue();

        mvc.perform(get("/api/applications/{id}/notes", appId).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].content").value("Phone screen went well"));

        mvc.perform(delete("/api/applications/{id}/notes/{noteId}", appId, noteId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/applications/{id}/notes", appId).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------- helpers ----------

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String toJson(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static Map<String, Object> applicationBody(String company, String status) {
        Map<String, Object> body = new HashMap<>();
        body.put("company", company);
        body.put("position", "Java Developer");
        body.put("status", status);
        return body;
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", "password123", "fullName", "Test User"))))
                .andExpect(status().isCreated());
    }

    private String registerAndLogin() throws Exception {
        String email = uniqueEmail();
        register(email);
        String response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", "password123"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    private long createApplication(String token, String company, String status) throws Exception {
        String response = mvc.perform(post("/api/applications").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(applicationBody(company, status))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }
}
