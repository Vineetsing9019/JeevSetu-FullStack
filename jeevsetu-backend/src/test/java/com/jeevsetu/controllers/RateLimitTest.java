package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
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

import com.jayway.jsonpath.JsonPath;

// RateLimitFilter (Bucket4j): too many requests -> 429 with Retry-After and the usual error shape.
// The demo profile trusts 1 proxy, so the LAST address in X-Forwarded-For is the visitor.
// Each test uses its own made-up address, so the tests don't share buckets.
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
        return wrongLogin("/api/auth/login", ip);
    }

    private MockHttpServletRequestBuilder wrongLogin(String path, String forwardedFor) {
        return post(java.net.URI.create(path)).header("X-Forwarded-For", forwardedFor)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@gmail.com\",\"password\":\"Wrong@123\"}");
    }

    private String token(String email, String password, String ip) throws Exception {
        String body = mvc.perform(post("/api/auth/login").header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    @Test
    @DisplayName("a made-up address in front of X-Forwarded-For does not give a fresh bucket (the last address counts)")
    void madeUpForwardedForIsIgnored() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(wrongLogin("/api/auth/login", "198.51.100." + i + ", 203.0.113.20")).andExpect(status().isUnauthorized());
        }
        mvc.perform(wrongLogin("/api/auth/login", "198.51.100.99, 203.0.113.20")).andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("the same path written differently (/api/auth/%6cogin) counts against the same login bucket")
    void encodedPathSharesTheBucket() throws Exception {
        String[] spellings = { "/api/auth/login", "/api/auth/%6cogin", "/api/auth/l%6fgin", "/api/auth/lo%67in", "/api/auth/logi%6e" };
        for (int i = 0; i < 10; i++) {
            mvc.perform(wrongLogin(spellings[i % spellings.length], "203.0.113.21")).andExpect(status().isUnauthorized());
        }
        mvc.perform(wrongLogin("/api/auth/%6c%6fgin", "203.0.113.21")).andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("logged-in people behind one Wi-Fi each get their own 120 a minute; a guest there has the address's bucket")
    void loggedInPeopleDoNotShareABucket() throws Exception {
        String ip = "203.0.113.22";
        String rohit = token("rohit@gmail.com", "Rohit@123", ip);
        String sneha = token("sneha@gmail.com", "Sneha@123", ip);
        assertThat(refusedOutOf150(get("/api/ping").header("X-Forwarded-For", ip).header("Authorization", rohit))).isPositive();
        mvc.perform(get("/api/ping").header("X-Forwarded-For", ip).header("Authorization", sneha)).andExpect(status().isOk());
        mvc.perform(get("/api/ping").header("X-Forwarded-For", ip)).andExpect(status().isOk());       // a guest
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
        assertThat(refusedOutOf150(get("/api/ping").header("X-Forwarded-For", "203.0.113.4"))).isPositive();
    }

    // Sends the same request 150 times and counts the 429 answers. The bucket holds 120 and gets 2 tokens back
    // every second, so on a slow computer a few more than 120 pass: that is why this does not check "the 121st".
    private int refusedOutOf150(MockHttpServletRequestBuilder request) throws Exception {
        int refused = 0;
        for (int i = 0; i < 150; i++) {
            if (mvc.perform(request).andReturn().getResponse().getStatus() == 429) {
                refused++;
            }
        }
        return refused;
    }
}
