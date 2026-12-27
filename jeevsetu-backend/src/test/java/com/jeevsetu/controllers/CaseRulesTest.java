package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.repositories.RescueCaseRepository;

// The rules around an SOS, through the real API on the demo database (H2 in memory + sample data):
// who can be the helper, who can free an SOS, what the admin can do on the public demo.
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false",
        "app.rate-limit.enabled=false" })
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CaseRulesTest {

    @Autowired private MockMvc mvc;
    @Autowired private RescueCaseRepository caseRepository;

    private static final String ADMIN = "vineet@gmail.com";

    private String json(String... pairs) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < pairs.length; i += 2) {
            if (i > 0) sb.append(',');
            sb.append('"').append(pairs[i]).append("\":\"").append(pairs[i + 1]).append('"');
        }
        return sb.append('}').toString();
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    // register + verify a new (non-sample) account, returns its token
    private String newAccount(String name, String email, String phone) throws Exception {
        String reg = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("name", name, "email", email, "phone", phone, "city", "Thane", "password", "Rahul@123")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(reg, "$.devCode");
        String body = mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "code", code)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    // sends an SOS (no photo) and returns its id
    private int sendSos(String token) throws Exception {
        String body = mvc.perform(multipart("/api/cases").param("animal", "DOG").param("problem", "BLEEDING")
                        .param("urgency", "EMERGENCY").param("latitude", "19.2000").param("longitude", "72.9700")
                        .param("city", "Thane").header("Authorization", token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.case.id");
    }

    @Test
    @DisplayName("one person can be on the way to 2 SOS, the third 'I'm going' gets 409")
    void atMostTwoSosAtOnce() throws Exception {
        String reporter = newAccount("Rahul Sharma", "cap.reporter@example.com", "9811111101");
        String helper = newAccount("Neha Kulkarni", "cap.helper@example.com", "9811111102");
        int first = sendSos(reporter), second = sendSos(reporter), third = sendSos(reporter);

        mvc.perform(put("/api/cases/{id}/help", first).header("Authorization", helper)).andExpect(status().isOk())
                .andExpect(jsonPath("$.releaseAt").isNotEmpty());
        mvc.perform(put("/api/cases/{id}/help", second).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(put("/api/cases/{id}/help", third).header("Authorization", helper)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You are already going to 2 SOS. Reach one first, or tap I can't go anymore on one."));

        // after reaching one, there is room again
        mvc.perform(put("/api/cases/{id}/reached", first).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(put("/api/cases/{id}/help", third).header("Authorization", helper)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("the reporter can free an SOS whose helper 'reached' but never came; it is OPEN again for others")
    void reporterFreesStuckSos() throws Exception {
        String reporter = newAccount("Rahul Sharma", "stuck.reporter@example.com", "9811111103");
        String helper = newAccount("Neha Kulkarni", "stuck.helper@example.com", "9811111104");
        int id = sendSos(reporter);
        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(put("/api/cases/{id}/reached", id).header("Authorization", helper)).andExpect(status().isOk());

        mvc.perform(put("/api/cases/{id}/release", id).header("Authorization", reporter)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.helper").doesNotExist());
        mvc.perform(get("/api/cases/{id}", id))
                .andExpect(jsonPath("$.updates[-1:].text").value("Rahul says the helper did not come. The SOS is open again"));
    }

    @Test
    @DisplayName("blocking a helper opens every SOS they were going to")
    void blockingAHelperFreesTheirSos() throws Exception {
        String reporter = newAccount("Rahul Sharma", "block.reporter@example.com", "9811111105");
        String helper = newAccount("Neha Kulkarni", "block.helper@example.com", "9811111106");
        int id = sendSos(reporter);
        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", helper)).andExpect(status().isOk());
        int helperId = JsonPath.read(mvc.perform(get("/api/me").header("Authorization", helper))
                .andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(put("/api/admin/users/{id}/toggle-active", helperId).header("Authorization", login(ADMIN, "Vineet@123")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/cases/{id}", id)).andExpect(jsonPath("$.case.status").value("OPEN"))
                .andExpect(jsonPath("$.case.helper").doesNotExist());
    }

    @Test
    @DisplayName("'Report as fake' and a timeline update do not change the SOS version number (no false 409 for the helper)")
    void flagAndUpdateKeepTheVersion() throws Exception {
        String reporter = newAccount("Rahul Sharma", "ver.reporter@example.com", "9811111107");
        String other = newAccount("Neha Kulkarni", "ver.other@example.com", "9811111108");
        int id = sendSos(reporter);
        long before = caseRepository.findById((long) id).orElseThrow().getVersion();

        mvc.perform(post("/api/cases/{id}/flag", id).header("Authorization", other)).andExpect(status().isOk());
        mvc.perform(multipart("/api/cases/{id}/updates", id).param("text", "Still here, near the gate")
                .header("Authorization", reporter)).andExpect(status().isCreated());

        RescueCase after = caseRepository.findById((long) id).orElseThrow();
        assertThat(after.getVersion()).isEqualTo(before);
        assertThat(after.getFlagCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("on the public demo the admin can't remove or keep a sample SOS (403), but can remove a visitor's SOS")
    void sampleSosProtectedOnDemo() throws Exception {
        String admin = login(ADMIN, "Vineet@123");
        long sampleId = caseRepository.findAll().stream().filter(RescueCase::isDemo).findFirst().orElseThrow().getId();
        String message = "Not allowed on the public demo, so the next visitor sees the same data.";

        mvc.perform(put("/api/admin/cases/{id}/remove", sampleId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json("reason", "testing the demo")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value(message));
        mvc.perform(put("/api/admin/cases/{id}/keep", sampleId).header("Authorization", admin))
                .andExpect(status().isForbidden());

        int mine = sendSos(newAccount("Rahul Sharma", "demo.visitor@example.com", "9811111109"));
        mvc.perform(put("/api/admin/cases/{id}/remove", mine).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json("reason", "testing the demo")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.removed").value(true));
    }
}
