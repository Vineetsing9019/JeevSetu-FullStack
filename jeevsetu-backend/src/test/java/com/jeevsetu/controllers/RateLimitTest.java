package com.jeevsetu.controllers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// RateLimitFilter (Bucket4j): too many requests from one IP -> 429 with Retry-After and the usual error shape.
// Each test uses its own made-up IP (X-Forwarded-For), so the tests don't share buckets.
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false" })
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RateLimitTest {

    @Autowired
    private MockMvc mvc;

    private MockHttpServletRequestBuilder wrongLogin(String ip) {
        return post("/api/auth/login").header("X-Forwarded-For", ip + ", 10.0.0.1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@gmail.com\",\"password\":\"Wrong@123\"}");
    }

    @Test
    @DisplayName("login: 10 a minute per IP, the 11th gets 429 with Retry-After; another IP is not affected")
    void loginLimit() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(wrongLogin("203.0.113.1")).andExpect(status().isUnauthorized());
        }
        mvc.perform(wrongLogin("203.0.113.1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.title").value("Too Many Requests"))
                .andExpect(jsonPath("$.message").isString());
        mvc.perform(wrongLogin("203.0.113.2")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("forgot password: 5 in 10 minutes per IP")
    void codeLimit() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/forgot-password").header("X-Forwarded-For", "203.0.113.3")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"amit@gmail.com\"}"))
                    .andExpect(status().isForbidden());         // reset is off on the demo
        }
        mvc.perform(post("/api/auth/forgot-password").header("X-Forwarded-For", "203.0.113.3")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"amit@gmail.com\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("normal reading: 120 a minute per IP")
    void readLimit() throws Exception {
        for (int i = 0; i < 120; i++) {
            mvc.perform(get("/api/ping").header("X-Forwarded-For", "203.0.113.4")).andExpect(status().isOk());
        }
        mvc.perform(get("/api/ping").header("X-Forwarded-For", "203.0.113.4")).andExpect(status().isTooManyRequests());
    }
}
