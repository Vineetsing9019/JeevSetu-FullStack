package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

import com.jayway.jsonpath.JsonPath;
import com.jeevsetu.DemoData;
import com.jeevsetu.dto.Forms;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.repositories.ClinicRepository;
import com.jeevsetu.repositories.HelplineRepository;
import com.jeevsetu.repositories.RescueCaseRepository;
import com.jeevsetu.repositories.UserRepository;
import com.jeevsetu.services.CaseTimeoutJob;

// The public online demo ("demo" profile: app.demo.show-code=true). Anybody can press Try as Admin there,
// so it must not leak real people's data, and nobody may break the sample data for the next visitor.
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false",
        "app.rate-limit.enabled=false" })
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DemoSafetyTest {

    @Autowired private MockMvc mvc;
    @Autowired private DemoData demoData;
    @Autowired private UserRepository userRepository;
    @Autowired private RescueCaseRepository caseRepository;
    @Autowired private ClinicRepository clinicRepository;
    @Autowired private HelplineRepository helplineRepository;
    @Autowired private CaseTimeoutJob timeoutJob;

    private String json(String... pairs) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < pairs.length; i += 2) {
            if (i > 0) sb.append(',');
            sb.append('"').append(pairs[i]).append("\":\"").append(pairs[i + 1]).append('"');
        }
        return sb.append('}').toString();
    }

    private String token(String body) {
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    private String login(String email, String password) throws Exception {
        return token(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    // register + verify a new (non-sample) account on the demo, returns its token
    private String newAccount(String email, String phone) throws Exception {
        String reg = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("name", "Rahul Sharma", "email", email, "phone", phone, "city", "Thane",
                                "password", "Rahul@123")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(reg, "$.devCode");
        return token(mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "code", code)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    @DisplayName("forgot password on the demo: 403 with a clear message, never a devCode")
    void forgotPasswordOff() throws Exception {
        newAccount("victim@gmail.com", "9812345210");
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "victim@gmail.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "The free demo can't send emails, so password reset is off here. Make a new account or use Try as User."))
                .andExpect(jsonPath("$.devCode").doesNotExist());
        // the same for an unknown email (nobody can find out who has an account)
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "nobody@gmail.com")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.devCode").doesNotExist());
        // asking again for a reset code is off too
        mvc.perform(post("/api/auth/resend-code").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "victim@gmail.com", "purpose", "RESET_PASSWORD")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.devCode").doesNotExist());
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "victim@gmail.com", "code", "123456", "newPassword", "Hacker@123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("on the demo, wrong passwords never lock the sample admin")
    void sampleAdminNeverLocked() throws Exception {
        for (int i = 0; i < 7; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(json("email", "vineet@gmail.com", "password", "Wrong@123")))
                    .andExpect(status().isUnauthorized());
        }
        login("vineet@gmail.com", "Vineet@123");      // still works
    }

    @Test
    @DisplayName("demo admin sees a real person's phone, email and address partly hidden; samples in full")
    void adminSeesMaskedDetails() throws Exception {
        newAccount("rahul.sharma@gmail.com", "9876543210");
        String admin = login("vineet@gmail.com", "Vineet@123");
        String list = mvc.perform(get("/api/admin/users").header("Authorization", admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        List<String> phones = JsonPath.read(list, "$[?(@.email == 'r•••@gmail.com')].phone");
        assertThat(phones).contains("98•••••210");
        List<String> names = JsonPath.read(list, "$[?(@.email == 'r•••@gmail.com')].name");
        assertThat(names).contains("Rahul S.");
        assertThat(list).doesNotContain("rahul.sharma@gmail.com").doesNotContain("9876543210");

        // a sample account is made up, so it is shown in full
        List<String> amit = JsonPath.read(list, "$[?(@.email == 'amit@gmail.com')].phone");
        assertThat(amit).containsExactly("9000000002");

        // searching by a real person's email finds nothing
        mvc.perform(get("/api/admin/users").param("q", "rahul.sharma@").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("demo admin can't block sample accounts or change sample clinics / helplines (403)")
    void sampleDataProtected() throws Exception {
        String admin = login("vineet@gmail.com", "Vineet@123");
        long amitId = userRepository.findByEmailIgnoreCase("amit@gmail.com").orElseThrow().getId();
        long clinicId = clinicRepository.findAll().get(0).getId();
        long helplineId = helplineRepository.findAll().get(0).getId();
        String message = "Not allowed on the public demo, so the next visitor sees the same data.";

        mvc.perform(put("/api/admin/users/{id}/toggle-active", amitId).header("Authorization", admin))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value(message));
        mvc.perform(delete("/api/admin/clinics/{id}", clinicId).header("Authorization", admin))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value(message));
        mvc.perform(delete("/api/admin/helplines/{id}", helplineId).header("Authorization", admin))
                .andExpect(status().isForbidden());
        String clinic = "{\"name\":\"Test Clinic\",\"type\":\"PRIVATE\",\"area\":\"Naupada\",\"address\":\"Gokhale Road\","
                + "\"city\":\"Thane\",\"phone\":\"9000000199\",\"latitude\":19.19,\"longitude\":72.97,\"open24h\":true}";
        mvc.perform(put("/api/admin/clinics/{id}", clinicId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(clinic))
                .andExpect(status().isForbidden());

        // a clinic the admin added on the demo can be edited and deleted
        String added = mvc.perform(post("/api/admin/clinics").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(clinic))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int newId = JsonPath.read(added, "$.id");
        mvc.perform(delete("/api/admin/clinics/{id}", newId).header("Authorization", admin)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("every sample clinic and helpline number passes the form's phone rule, so an edit can be saved")
    void samplePhonesAreValid() {
        clinicRepository.findAll().forEach(c -> assertThat(c.getPhone()).matches(Forms.CLINIC_PHONE));
        helplineRepository.findAll().forEach(h -> assertThat(h.getPhone()).matches(Forms.CLINIC_PHONE));
    }

    @Test
    @DisplayName("auto-release job on the real database: a late non-sample helper is released, sample SOS stay as they are")
    void autoReleaseJob() {
        List<RescueCase> going = caseRepository.findAll().stream()
                .filter(c -> c.getStatus() == CaseStatus.GOING && !c.isReached()).toList();
        assertThat(going.size()).isGreaterThanOrEqualTo(2);
        RescueCase late = going.get(0);
        late.setDemo(false);                                    // like an SOS a visitor made
        late.setGoingAt(LocalDateTime.now().minusMinutes(90));
        caseRepository.save(late);
        RescueCase sample = going.get(1);
        sample.setGoingAt(LocalDateTime.now().minusMinutes(90));
        caseRepository.save(sample);

        timeoutJob.run();

        assertThat(caseRepository.findById(late.getId()).orElseThrow().getStatus()).isEqualTo(CaseStatus.OPEN);
        assertThat(caseRepository.findById(sample.getId()).orElseThrow().getStatus()).isEqualTo(CaseStatus.GOING);
    }

    @Test
    @DisplayName("the nightly demo reset puts the sample data back and removes visitors' accounts")
    void nightlyReset() throws Exception {
        newAccount("visitor@gmail.com", "9811111111");
        long casesBefore = caseRepository.count();
        demoData.nightlyReset();
        assertThat(DemoData.ready).isTrue();
        assertThat(userRepository.findByEmailIgnoreCase("visitor@gmail.com")).isEmpty();
        assertThat(userRepository.count()).isEqualTo(10);
        assertThat(caseRepository.count()).isEqualTo(casesBefore);
        assertThat(clinicRepository.count()).isEqualTo(15);
        login("amit@gmail.com", "Amit@123");
    }
}
