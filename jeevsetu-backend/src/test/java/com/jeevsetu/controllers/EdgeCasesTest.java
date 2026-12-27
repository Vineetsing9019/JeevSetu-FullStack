package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

// Odd input and "at the same moment" cases: the answer is always a clean 4xx in the usual error shape, never a 500
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false",
        "app.rate-limit.enabled=false" })
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class EdgeCasesTest {

    @Autowired private MockMvc mvc;

    private String adminToken() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"vineet@gmail.com\",\"password\":\"Vineet@123\"}"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    private String registerBody(String email) {
        return "{\"name\":\"Meera Nair\",\"email\":\"" + email + "\",\"phone\":\"9822222201\",\"city\":\"Thane\",\"password\":\"Meera@123\"}";
    }

    @Test
    @DisplayName("lat=NaN or radiusKm=NaN is refused (400), on SOS and on clinics")
    void notANumberIsRefused() throws Exception {
        mvc.perform(get("/api/cases?lat=NaN&lng=NaN")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Pick the place on the map."));
        mvc.perform(get("/api/cases?lat=19.2&lng=72.9&radiusKm=NaN")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/cases/counts?lat=NaN&lng=72.9")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/clinics?lat=NaN&lng=NaN")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("an id that is only a space (/api/cases/%20) is 400, not 500")
    void blankIdIsBadRequest() throws Exception {
        mvc.perform(get(URI.create("/api/cases/%20"))).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.message").value("Please check the request."));
        mvc.perform(get(URI.create("/api/clinics/%20"))).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("/error answers in the usual error shape (problem JSON with a message)")
    void errorPageIsProblemJson() throws Exception {
        mvc.perform(get("/error")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404)).andExpect(jsonPath("$.message").value("Not found."));
    }

    @Test
    @DisplayName("asking for a code twice answers the same for an email with an account and one without")
    void resendDoesNotShowWhoHasAnAccount() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registerBody("known@example.com")))
                .andExpect(status().isOk());
        String known = "{\"email\":\"known@example.com\",\"purpose\":\"VERIFY_EMAIL\"}";
        String unknown = "{\"email\":\"nobody.here@example.com\",\"purpose\":\"VERIFY_EMAIL\"}";
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/auth/resend-code").contentType(MediaType.APPLICATION_JSON).content(known))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("We sent a new code."));
            mvc.perform(post("/api/auth/resend-code").contentType(MediaType.APPLICATION_JSON).content(unknown))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("We sent a new code."));
        }
    }

    @Test
    @DisplayName("40 wrong codes sent at the same moment: at most 5 are looked at, the rest get 'Too many tries'")
    void codeTriesAreCountedSafely() throws Exception {
        String reg = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registerBody("guess.fast@example.com")))
                .andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(reg, "$.devCode");
        String wrong = code.equals("000000") ? "111111" : "000000";
        String body = "{\"email\":\"guess.fast@example.com\",\"code\":\"" + wrong + "\"}";

        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Callable<String>> guesses = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            guesses.add(() -> JsonPath.read(mvc.perform(post("/api/auth/verify-email")
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getContentAsString(), "$.message"));
        }
        int looked = 0;
        for (Future<String> answer : pool.invokeAll(guesses)) {
            if (answer.get().equals("Wrong or expired code.")) {
                looked++;
            }
        }
        pool.shutdown();
        assertThat(looked).isLessThanOrEqualTo(5);      // before this fix about 13 of the 40 were looked at

        // and now even the right code is refused
        mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"guess.fast@example.com\",\"code\":\"" + code + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Too many tries. Ask for a new code."));
    }

    @Test
    @DisplayName("names and cities in Marathi / Hindi and names like O'Brien or Anne-Marie are accepted; digits are not")
    void namesInAnyLanguage() throws Exception {
        String ok = "{\"name\":\"विनीत गिरासे\",\"email\":\"marathi.name@example.com\",\"phone\":\"9822222202\",\"city\":\"ठाणे\",\"password\":\"Meera@123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(ok)).andExpect(status().isOk());
        String latin = "{\"name\":\"Anne-Marie O'Brien\",\"email\":\"latin.name@example.com\",\"phone\":\"9822222203\",\"city\":\"Navi Mumbai\",\"password\":\"Meera@123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(latin)).andExpect(status().isOk());
        String digits = "{\"name\":\"Rahul123\",\"email\":\"digits.name@example.com\",\"phone\":\"9822222204\",\"city\":\"Thane\",\"password\":\"Meera@123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(digits)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Name must be 2-40 letters."));
        assertThat("साप").matches(com.jeevsetu.dto.Forms.ANIMAL_OTHER);
        assertThat("Guinea-fowl").matches(com.jeevsetu.dto.Forms.ANIMAL_OTHER);
        assertThat("Dog2").doesNotMatch(com.jeevsetu.dto.Forms.ANIMAL_OTHER);
    }

    @Test
    @DisplayName("the helplines list is kept in memory, and an admin change shows at once (the saved list is forgotten)")
    void cachedListsFollowAdminChanges() throws Exception {
        String admin = adminToken();
        int before = ((java.util.List<?>) JsonPath.read(mvc.perform(get("/api/helplines")).andReturn().getResponse().getContentAsString(), "$")).size();
        mvc.perform(get("/api/helplines")).andExpect(jsonPath("$.length()").value(before));         // from memory

        String added = mvc.perform(post("/api/admin/helplines").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cache Check Line\",\"kind\":\"NGO\",\"city\":\"All India\",\"phone\":\"1800 123 456\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/helplines")).andExpect(jsonPath("$.length()").value(before + 1));
        int id = JsonPath.read(added, "$.id");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/admin/helplines/{id}", id)
                .header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/helplines")).andExpect(jsonPath("$.length()").value(before));

        // the same for clinics (also used for "3 nearest clinics" on the SOS page)
        int clinics = ((java.util.List<?>) JsonPath.read(mvc.perform(get("/api/clinics")).andReturn().getResponse().getContentAsString(), "$")).size();
        mvc.perform(post("/api/admin/clinics").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Cache Check Clinic\",\"type\":\"PRIVATE\",\"area\":\"Naupada\",\"address\":\"Gokhale Road\","
                        + "\"city\":\"Thane\",\"phone\":\"9000000198\",\"latitude\":19.19,\"longitude\":72.97,\"open24h\":true}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/clinics")).andExpect(jsonPath("$.length()").value(clinics + 1));
    }

    @Test
    @DisplayName("a helpline phone with no digits is refused (400) and the same helpline twice is refused (409)")
    void phoneNeedsDigitsAndNoDuplicates() throws Exception {
        String admin = adminToken();
        mvc.perform(post("/api/admin/helplines").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mod Test Line\",\"kind\":\"NGO\",\"city\":\"Thane\",\"phone\":\"- - -\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Enter a valid phone number."));
        String good = "{\"name\":\"Mod Test Line\",\"kind\":\"NGO\",\"city\":\"Thane\",\"phone\":\"022-2534 1000\"}";
        mvc.perform(post("/api/admin/helplines").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/admin/helplines").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("This helpline is already in the list."));
    }
}
