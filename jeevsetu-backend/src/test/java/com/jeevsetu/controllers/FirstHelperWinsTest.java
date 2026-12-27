package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.RescueCaseRepository;
import com.jeevsetu.repositories.UserRepository;

// The headline rule: when two people press "I'm going" on the same SOS at the same moment, exactly one wins.
// It is kept by the @Version number in RescueCase (optimistic locking): the second save still carries the
// old number, the database refuses it, and that person gets 409.
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWtleS1mb3ItamVldnNldHUtdW5pdC10ZXN0cy0xMjM0NTY3OA==",
        "app.otp.print-code=false",
        "app.rate-limit.enabled=false" })
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class FirstHelperWinsTest {

    @Autowired private MockMvc mvc;
    @Autowired private RescueCaseRepository caseRepository;
    @Autowired private UserRepository userRepository;

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    // a new account (the sample users already have open SOS, and one person can have 5 open at most)
    private String newReporter(String email) throws Exception {
        String reg = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Meera Nair\",\"email\":\"" + email + "\",\"phone\":\"9833333301\",\"city\":\"Thane\",\"password\":\"Meera@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String body = mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"code\":\"" + JsonPath.read(reg, "$.devCode") + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    private int sendSos(String token) throws Exception {
        String body = mvc.perform(multipart("/api/cases").param("animal", "DOG").param("problem", "ACCIDENT")
                        .param("urgency", "EMERGENCY").param("latitude", "19.5000").param("longitude", "72.7000")
                        .header("Authorization", token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.case.id");
    }

    @Test
    @DisplayName("the database refuses a save that carries an old version number (the rule itself)")
    void staleSaveIsRefused() throws Exception {
        long id = sendSos(newReporter("version.reporter@example.com"));
        User rohit = userRepository.findByEmail("rohit@gmail.com").orElseThrow();
        User sneha = userRepository.findByEmail("sneha@gmail.com").orElseThrow();

        // two people open the same SOS: both copies have the same version number
        RescueCase rohitsCopy = caseRepository.findById(id).orElseThrow();
        RescueCase snehasCopy = caseRepository.findById(id).orElseThrow();

        rohitsCopy.setHelper(rohit);
        rohitsCopy.setStatus(CaseStatus.GOING);
        caseRepository.save(rohitsCopy);                    // saved: the version number goes up by 1

        snehasCopy.setHelper(sneha);
        snehasCopy.setStatus(CaseStatus.GOING);
        assertThatThrownBy(() -> caseRepository.save(snehasCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(caseRepository.findWithPeopleById(id).orElseThrow().getHelper().getId()).isEqualTo(rohit.getId());
    }

    @Test
    @DisplayName("two people press I'm going at the same moment: one gets 200, the other 409, and there is one helper")
    void twoHelpersAtTheSameMoment() throws Exception {
        String reporter = newReporter("race.reporter@example.com");
        String rohit = login("rohit@gmail.com", "Rohit@123");
        String sneha = login("sneha@gmail.com", "Sneha@123");
        ExecutorService pool = Executors.newFixedThreadPool(2);

        for (int round = 0; round < 5; round++) {           // 5 fresh SOS, so a lucky order can't hide a bug
            int id = sendSos(reporter);
            CountDownLatch start = new CountDownLatch(1);
            Callable<Integer> rohitGoes = () -> {
                start.await();
                return mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", rohit)).andReturn().getResponse().getStatus();
            };
            Callable<Integer> snehaGoes = () -> {
                start.await();
                return mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", sneha)).andReturn().getResponse().getStatus();
            };
            Future<Integer> first = pool.submit(rohitGoes);
            Future<Integer> second = pool.submit(snehaGoes);
            start.countDown();                              // both go now

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 409);
            RescueCase saved = caseRepository.findWithPeopleById((long) id).orElseThrow();
            assertThat(saved.getStatus()).isEqualTo(CaseStatus.GOING);
            assertThat(saved.getHelper()).isNotNull();

            // finish this SOS, so the "2 SOS at once" and "5 open SOS" limits do not stop the next round
            mvc.perform(put("/api/cases/{id}/safe", id).header("Authorization", reporter)).andExpect(status().isOk());
        }
        pool.shutdown();
    }
}
