package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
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
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.jeevsetu.models.OtpCode;
import com.jeevsetu.repositories.OtpCodeRepository;
import com.jeevsetu.services.OtpService;

// Register -> email code -> login, the 5-wrong-passwords lock, and the SOS contact card, over HTTP
// (demo profile: the code comes back as devCode because the free demo can't send email)
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false",
        "app.rate-limit.enabled=false" })
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AuthFlowTest {

    @Autowired private MockMvc mvc;
    @Autowired private OtpCodeRepository otpCodeRepository;

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private String token(String email, String password) throws Exception {
        String body = login(email, password).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    // registers and returns the devCode
    private String register(String email) throws Exception {
        String body = postJson("/api/auth/register", "{\"name\":\"Meera Nair\",\"email\":\"" + email
                + "\",\"phone\":\"9822000111\",\"city\":\"Thane\",\"password\":\"Meera@123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devCode").isString())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.devCode");
    }

    private String verifyBody(String email, String code) {
        return "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}";
    }

    private String otherCode(String code) {
        return code.equals("111111") ? "222222" : "111111";
    }

    @Test
    @DisplayName("register -> wrong code 400 -> right code gives a token -> login works")
    void registerVerifyLogin() throws Exception {
        String code = register("meera@gmail.com");

        // not verified yet: login says so (403 NOT_VERIFIED)
        login("meera@gmail.com", "Meera@123").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_VERIFIED"));

        postJson("/api/auth/verify-email", verifyBody("meera@gmail.com", otherCode(code)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Wrong or expired code."));

        postJson("/api/auth/verify-email", verifyBody("meera@gmail.com", code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.user.email").value("meera@gmail.com"));

        // the same code can't be used twice
        postJson("/api/auth/verify-email", verifyBody("meera@gmail.com", code)).andExpect(status().isBadRequest());

        login("meera@gmail.com", "Meera@123").andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("USER"));
    }

    @Test
    @DisplayName("an expired code is refused even if it is right")
    void expiredCode() throws Exception {
        String code = register("old.code@gmail.com");
        OtpCode otp = otpCodeRepository.findFirstByEmailAndPurposeOrderByIdDesc("old.code@gmail.com", OtpService.VERIFY_EMAIL)
                .orElseThrow();
        otp.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        otpCodeRepository.save(otp);

        postJson("/api/auth/verify-email", verifyBody("old.code@gmail.com", code))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Wrong or expired code."));
    }

    @Test
    @DisplayName("5 wrong codes: even the right code is refused, a new one must be asked for")
    void tooManyWrongCodes() throws Exception {
        String code = register("guess@gmail.com");
        for (int i = 0; i < 5; i++) {
            postJson("/api/auth/verify-email", verifyBody("guess@gmail.com", otherCode(code))).andExpect(status().isBadRequest());
        }
        postJson("/api/auth/verify-email", verifyBody("guess@gmail.com", code))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Too many tries. Ask for a new code."));
    }

    @Test
    @DisplayName("a normal account is locked for 10 minutes after 5 wrong passwords (429), even for the right one")
    void normalAccountLocks() throws Exception {
        String code = register("lockme@gmail.com");
        postJson("/api/auth/verify-email", verifyBody("lockme@gmail.com", code)).andExpect(status().isOk());

        for (int i = 0; i < 4; i++) {
            login("lockme@gmail.com", "Wrong@123").andExpect(status().isUnauthorized());
        }
        login("lockme@gmail.com", "Wrong@123").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("Too many tries. Try again in 10 minutes."));
        login("lockme@gmail.com", "Meera@123").andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("sample accounts: 6 wrong passwords on the demo, then the right one still logs in")
    void sampleAccountNeverLocks() throws Exception {
        for (int i = 0; i < 6; i++) {
            login("amit@gmail.com", "Wrong@123").andExpect(status().isUnauthorized());
        }
        login("amit@gmail.com", "Amit@123").andExpect(status().isOk());
    }

    @Test
    @DisplayName("contact card: the reporter and the helper see each other's phone; others see none")
    void contactVisibility() throws Exception {
        String priya = token("priya@gmail.com", "Priya@123");
        String amit = token("amit@gmail.com", "Amit@123");
        String rohit = token("rohit@gmail.com", "Rohit@123");

        // a sample SOS Priya sent and Amit is going to
        String mine = mvc.perform(get("/api/cases/my").header("Authorization", priya))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(mine, "$[?(@.status == 'GOING' && @.helper.name == 'Amit Shah')].id");
        assertThat(ids).isNotEmpty();
        int id = ids.get(0);

        mvc.perform(get("/api/cases/{id}", id).header("Authorization", priya))
                .andExpect(jsonPath("$.case.contact.role").value("helper"))
                .andExpect(jsonPath("$.case.contact.name").value("Amit Shah"))
                .andExpect(jsonPath("$.case.contact.phone").value("9000000002"));
        mvc.perform(get("/api/cases/{id}", id).header("Authorization", amit))
                .andExpect(jsonPath("$.case.contact.role").value("reporter"))
                .andExpect(jsonPath("$.case.contact.phone").value("9000000003"));
        mvc.perform(get("/api/cases/{id}", id).header("Authorization", rohit))
                .andExpect(jsonPath("$.case.contact").doesNotExist());
        mvc.perform(get("/api/cases/{id}", id))
                .andExpect(jsonPath("$.case.contact").doesNotExist());

        // someone else pressing "I'm going" hears who is already going
        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", rohit))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Amit is already going to help. Thank you!"));
    }
}
