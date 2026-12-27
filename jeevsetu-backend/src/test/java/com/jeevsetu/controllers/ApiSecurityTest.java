package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

// The whole app (security + controllers + services + JPA) on the "demo" profile:
// in-memory H2 database filled with the sample data, no MySQL and no email needed.
@SpringBootTest(properties = {
        // a test-only signing key (Base64, 48 bytes); the real one comes from JWT_SECRET
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false",
        "app.rate-limit.enabled=false" })    // RateLimitTest checks the limits
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ApiSecurityTest {

    @Autowired
    private MockMvc mvc;

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    @Test
    @DisplayName("health check and API docs are open")
    void openEndpoints() throws Exception {
        mvc.perform(get("/api/ping")).andExpect(status().isOk()).andExpect(jsonPath("$.ready").value(true));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("JeevSetu API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    @DisplayName("Actuator: /actuator/health is open and shows only UP (no details); nothing else is exposed")
    void actuatorHealthOnly() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Permissions-Policy", "geolocation=(), camera=(), microphone=()"))
                .andExpect(header().exists("X-Request-Id"));
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env").header("Authorization", login("vineet@gmail.com", "Vineet@123")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/actuator/beans").header("Authorization", login("vineet@gmail.com", "Vineet@123")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("reading SOS, stats, clinics and helplines needs no login")
    void publicReads() throws Exception {
        mvc.perform(get("/api/cases")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/stats")).andExpect(status().isOk()).andExpect(jsonPath("$.needHelp").isNumber());
        mvc.perform(get("/api/clinics")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/helplines")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("my SOS, my profile and sending an SOS need a login (401)")
    void loginNeeded() throws Exception {
        mvc.perform(get("/api/cases/my")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Please log in again."));
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/cases")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").header("Authorization", "Bearer not-a-real-token")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a wrong password gives 401 with the same message as an unknown email")
    void wrongPassword() throws Exception {
        String wrong = "{\"email\":\"neha@gmail.com\",\"password\":\"nope\"}";
        String unknown = "{\"email\":\"nobody@gmail.com\",\"password\":\"nope\"}";
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Wrong email or password."));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(unknown))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Wrong email or password."));
    }

    @Test
    @DisplayName("admin pages: 403 for a user, 200 for the admin")
    void adminOnly() throws Exception {
        String user = login("rohit@gmail.com", "Rohit@123");
        String admin = login("vineet@gmail.com", "Vineet@123");

        mvc.perform(get("/api/admin/stats").header("Authorization", user)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the admin can do this."));
        mvc.perform(get("/api/admin/users").header("Authorization", user)).andExpect(status().isForbidden());

        mvc.perform(get("/api/admin/stats").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/users").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].email", hasItem("rohit@gmail.com")));
    }

    @Test
    @DisplayName("help flow over HTTP: help -> GOING, a second helper gets 409, release -> OPEN")
    void helpFlow() throws Exception {
        String sneha = login("sneha@gmail.com", "Sneha@123");
        String karan = login("karan@gmail.com", "Karan@123");

        // an OPEN SOS that Sneha did not report
        String list = mvc.perform(get("/api/cases").param("status", "OPEN"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(list, "$[?(@.reporter.name != 'Sneha Kulkarni' && @.helper == null)].id");
        assertThat(ids).isNotEmpty();
        long id = ids.get(0);

        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", sneha))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GOING"))
                .andExpect(jsonPath("$.helper.name").value("Sneha Kulkarni"));

        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", karan))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Sneha is already going to help. Thank you!"));

        mvc.perform(put("/api/cases/{id}/release", id).header("Authorization", karan))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/cases/{id}/release", id).header("Authorization", sneha))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.helper").doesNotExist());

        // Sneha's "I'm helping" list no longer has it
        mvc.perform(get("/api/cases/helping").header("Authorization", sneha))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) id))));
    }

    @Test
    @DisplayName("bad input gives 400 with a message, not a stack trace")
    void badInput() throws Exception {
        mvc.perform(get("/api/cases").param("status", "FLYING"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.trace").doesNotExist());
        mvc.perform(get("/api/cases").param("lat", "19.1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Send both lat and lng."));
    }

    @Test
    @DisplayName("errors are RFC 9457 problem details (application/problem+json) and keep \"message\" for React")
    void problemDetailShape() throws Exception {
        mvc.perform(get("/api/cases/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("SOS not found."))
                .andExpect(jsonPath("$.message").value("SOS not found."));
        // the security errors (401) have the same shape
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Please log in again."));
    }
}
