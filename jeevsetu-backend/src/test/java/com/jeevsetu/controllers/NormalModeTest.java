package com.jeevsetu.controllers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import com.jayway.jsonpath.JsonPath;

// The app as on your own PC (not the public demo): app.demo.show-code=false.
// Codes only go by email, never in an answer, and the admin sees the full details.
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false",
        "app.demo.show-code=false",
        "app.rate-limit.enabled=false" })
@AutoConfigureMockMvc
@ActiveProfiles("demo")     // still the in-memory H2 database with the sample data
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class NormalModeTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("forgot password: 200 with the same message for every email, and never a devCode")
    void forgotPasswordNoCode() throws Exception {
        for (String email : new String[] { "amit@gmail.com", "nobody@gmail.com" }) {
            mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("If this email has an account, we sent a code to it."))
                    .andExpect(jsonPath("$.devCode").doesNotExist());
        }
    }

    @Test
    @DisplayName("register: no devCode when email works (not the demo)")
    void registerNoCode() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kavya Rao\",\"email\":\"kavya@gmail.com\",\"phone\":\"9822000222\","
                                + "\"city\":\"Pune\",\"password\":\"Kavya@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devCode").doesNotExist());
    }

    @Test
    @DisplayName("not the demo: the admin sees full details")
    void adminSeesFullDetails() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"vineet@gmail.com\",\"password\":\"Vineet@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String admin = "Bearer " + JsonPath.read(body, "$.token");
        mvc.perform(get("/api/admin/users").param("q", "kavya").header("Authorization", admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/users").param("q", "amit").header("Authorization", admin))
                .andExpect(jsonPath("$[0].phone").value("9000000002"))
                .andExpect(jsonPath("$[0].email").value("amit@gmail.com"));
    }
}
