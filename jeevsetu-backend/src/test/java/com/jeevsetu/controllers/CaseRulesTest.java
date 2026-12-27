package com.jeevsetu.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
    @DisplayName("a stranger can't write in an SOS timeline (403); the reporter and the helper can")
    void onlyPeopleOfTheSosCanPostUpdates() throws Exception {
        String reporter = newAccount("Rahul Sharma", "tl.reporter@example.com", "9811111110");
        String helper = newAccount("Neha Kulkarni", "tl.helper@example.com", "9811111111");
        String stranger = newAccount("Ui Spammer", "tl.stranger@example.com", "9811111112");
        int id = sendSos(reporter);

        mvc.perform(multipart("/api/cases/{id}/updates", id).param("text", "abusive words here").header("Authorization", stranger))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the reporter, the helper or the admin can post an update here."));
        mvc.perform(multipart("/api/cases/{id}/updates", id).param("text", "It is under the blue car").header("Authorization", reporter))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.canDelete").value(true));
        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(multipart("/api/cases/{id}/updates", id).param("text", "Stuck in traffic, 10 minutes away").header("Authorization", helper))
                .andExpect(status().isCreated());
        // a helper who left can still add what they saw
        mvc.perform(put("/api/cases/{id}/release", id).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(multipart("/api/cases/{id}/updates", id).param("text", "My bike broke down, sorry").header("Authorization", helper))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("deleting a timeline update: the writer and the admin can, others can't, status lines never")
    void deleteTimelineUpdate() throws Exception {
        String reporter = newAccount("Rahul Sharma", "del.reporter@example.com", "9811111113");
        String helper = newAccount("Neha Kulkarni", "del.helper@example.com", "9811111114");
        String admin = login(ADMIN, "Vineet@123");
        int id = sendSos(reporter);
        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", helper)).andExpect(status().isOk());
        int mine = JsonPath.read(mvc.perform(multipart("/api/cases/{id}/updates", id).param("text", "First update")
                .header("Authorization", reporter)).andReturn().getResponse().getContentAsString(), "$.id");
        int rude = JsonPath.read(mvc.perform(multipart("/api/cases/{id}/updates", id).param("text", "Rude words")
                .header("Authorization", helper)).andReturn().getResponse().getContentAsString(), "$.id");
        String page = mvc.perform(get("/api/cases/{id}", id).header("Authorization", reporter))
                .andReturn().getResponse().getContentAsString();
        int statusLine = JsonPath.read(page, "$.updates[0].id");
        assertThat((Boolean) JsonPath.read(page, "$.updates[0].canDelete")).isFalse();         // "SOS sent"

        // the reporter can't delete the helper's update, the helper can't delete a status line
        mvc.perform(delete("/api/cases/{id}/updates/{u}", id, rude).header("Authorization", reporter)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/cases/{id}/updates/{u}", id, statusLine).header("Authorization", admin)).andExpect(status().isConflict());
        // own update: yes. The admin: any update. A wrong SOS id in the address: 404.
        mvc.perform(delete("/api/cases/{id}/updates/{u}", id, mine).header("Authorization", reporter))
                .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Update deleted."));
        mvc.perform(delete("/api/cases/{id}/updates/{u}", id + 999, rude).header("Authorization", admin)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/cases/{id}/updates/{u}", id, rude).header("Authorization", admin)).andExpect(status().isOk());

        mvc.perform(get("/api/cases/{id}", id)).andExpect(jsonPath("$.updates[?(@.text == 'Rude words')]").isEmpty())
                .andExpect(jsonPath("$.updates[?(@.text == 'First update')]").isEmpty());
        // the helper is told that the admin removed their update
        mvc.perform(get("/api/notifications").header("Authorization", helper))
                .andExpect(jsonPath("$[0].message").value("The admin removed your update on the Dog · Bleeding SOS."));
    }

    @Test
    @DisplayName("when the helper backs out, people nearby are told it needs a helper again (once per SOS); the admin is not told about every new SOS")
    void nearbyPeopleAreToldAgain() throws Exception {
        String reporter = newAccount("Rahul Sharma", "again.reporter@example.com", "9811111115");
        String helper = newAccount("Neha Kulkarni", "again.helper@example.com", "9811111116");
        String neighbour = newAccount("Sara Khan", "again.neighbour@example.com", "9811111117");
        mvc.perform(put("/api/me/location").header("Authorization", neighbour).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\":19.2010,\"longitude\":72.9710,\"locationName\":\"Near the SOS\"}")).andExpect(status().isOk());
        long adminBefore = unseen(login(ADMIN, "Vineet@123"));
        int id = sendSos(reporter);
        // the admin's saved place is far from this SOS, so the admin's bell does not change
        assertThat(unseen(login(ADMIN, "Vineet@123"))).isEqualTo(adminBefore);
        long afterNew = unseen(neighbour);                                      // "New SOS near you"

        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(put("/api/cases/{id}/release", id).header("Authorization", helper)).andExpect(status().isOk());
        assertThat(unseen(neighbour)).isEqualTo(afterNew + 1);
        mvc.perform(get("/api/notifications").header("Authorization", neighbour))
                .andExpect(jsonPath("$[0].message").value("Needs a helper again: Dog · Bleeding · Emergency, Thane (0.2 km)"))
                .andExpect(jsonPath("$[0].caseStatus").value("OPEN"))                   // the status of that SOS right now
                .andExpect(jsonPath("$[?(@.link == '/profile')].caseStatus").value(org.hamcrest.Matchers.contains((Object) null)));

        // a second go-and-leave on the same SOS does not alert everyone again
        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(put("/api/cases/{id}/release", id).header("Authorization", helper)).andExpect(status().isOk());
        assertThat(unseen(neighbour)).isEqualTo(afterNew + 1);
    }

    private long unseen(String token) throws Exception {
        return ((Number) JsonPath.read(mvc.perform(get("/api/notifications/count").header("Authorization", token))
                .andReturn().getResponse().getContentAsString(), "$.count")).longValue();
    }

    @Test
    @DisplayName("removing an SOS tells the helper and the people who reported it, not only the reporter")
    void removeTellsEveryone() throws Exception {
        String reporter = newAccount("Rahul Sharma", "rm.reporter@example.com", "9811111118");
        String helper = newAccount("Neha Kulkarni", "rm.helper@example.com", "9811111119");
        String flagger = newAccount("Sara Khan", "rm.flagger@example.com", "9811111120");
        int id = sendSos(reporter);
        mvc.perform(put("/api/cases/{id}/help", id).header("Authorization", helper)).andExpect(status().isOk());
        mvc.perform(post("/api/cases/{id}/flag", id).header("Authorization", flagger)).andExpect(status().isOk());

        mvc.perform(put("/api/admin/cases/{id}/remove", id).header("Authorization", login(ADMIN, "Vineet@123"))
                .contentType(MediaType.APPLICATION_JSON).content(json("reason", "Not a real animal"))).andExpect(status().isOk());

        mvc.perform(get("/api/notifications").header("Authorization", helper)).andExpect(jsonPath("$[0].message")
                .value("The Dog · Bleeding SOS you were helping was removed by the admin: Not a real animal"));
        mvc.perform(get("/api/notifications").header("Authorization", flagger)).andExpect(jsonPath("$[0].message")
                .value(org.hamcrest.Matchers.startsWith("Thanks for your report: the Dog · Bleeding SOS")));
    }

    @Test
    @DisplayName("the same animal at the same spot within the hour: the SOS is still sent, with similarId pointing at the first one")
    void similarSosIsPointedOut() throws Exception {
        String first = newAccount("Rahul Sharma", "same.first@example.com", "9811111121");
        String second = newAccount("Neha Kulkarni", "same.second@example.com", "9811111122");
        String place = "19.3456";
        String a = mvc.perform(multipart("/api/cases").param("animal", "COW").param("problem", "ACCIDENT").param("urgency", "EMERGENCY")
                .param("latitude", place).param("longitude", "72.8888").header("Authorization", first))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.similarId").doesNotExist()).andReturn().getResponse().getContentAsString();
        int firstId = JsonPath.read(a, "$.case.id");
        mvc.perform(multipart("/api/cases").param("animal", "COW").param("problem", "BLEEDING").param("urgency", "EMERGENCY")
                .param("latitude", "19.3459").param("longitude", "72.8888").header("Authorization", second))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.similarId").value(firstId));
        // another animal at the same place is not "the same"
        mvc.perform(multipart("/api/cases").param("animal", "CAT").param("problem", "SICK").param("urgency", "HELP")
                .param("latitude", place).param("longitude", "72.8888").header("Authorization", second))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.similarId").doesNotExist());
    }

    @Test
    @DisplayName("lists come one page at a time (default 50, at most 100) and the numbers on the tabs match the list")
    void listsArePagedAndCountsMatch() throws Exception {
        String near = "lat=19.186&lng=72.975&radiusKm=25";
        // page size and the next page
        String firstTwo = mvc.perform(get("/api/cases?" + near + "&size=2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2)).andReturn().getResponse().getContentAsString();
        String third = mvc.perform(get("/api/cases?" + near + "&size=2&page=1")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((Integer) JsonPath.read(third, "$[0].id")).isNotIn((Integer) JsonPath.read(firstTwo, "$[0].id"),
                (Integer) JsonPath.read(firstTwo, "$[1].id"));
        // nearest first inside the same urgency: the distances never go down
        String all = mvc.perform(get("/api/cases?" + near + "&size=100")).andReturn().getResponse().getContentAsString();
        java.util.List<String> urgency = JsonPath.read(all, "$[*].urgency");
        java.util.List<Double> km = JsonPath.read(all, "$[*].distanceKm");
        for (int i = 1; i < km.size(); i++) {
            if (urgency.get(i).equals(urgency.get(i - 1))) {
                assertThat(km.get(i)).isGreaterThanOrEqualTo(km.get(i - 1));
            } else {
                assertThat(urgency.get(i - 1)).isEqualTo("EMERGENCY");      // emergencies come first
            }
            assertThat(km.get(i)).isLessThanOrEqualTo(25.0);
        }
        // a size over 100 is cut to 100, a wrong page is 400
        mvc.perform(get("/api/cases?status=ALL&size=5000")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.lessThanOrEqualTo(100)));
        mvc.perform(get("/api/cases?page=-1")).andExpect(status().isBadRequest());

        // the tab numbers (counted by the database) are the sizes of the lists
        String counts = mvc.perform(get("/api/cases/counts?" + near)).andReturn().getResponse().getContentAsString();
        for (String[] pair : new String[][] { { "OPEN", "open" }, { "GOING", "going" }, { "AT_VET", "atVet" }, { "SAFE", "safe" }, { "CLOSED", "closed" } }) {
            String list = mvc.perform(get("/api/cases?" + near + "&size=100&status=" + pair[0])).andReturn().getResponse().getContentAsString();
            assertThat(((java.util.List<?>) JsonPath.read(list, "$")).size())
                    .isEqualTo(((Number) JsonPath.read(counts, "$." + pair[1])).intValue());
        }
        // my own SOS are not in my Nearby list or numbers, but a guest sees them
        String amit = login("amit@gmail.com", "Amit@123");
        String mine = mvc.perform(get("/api/cases?status=ALL&size=100").header("Authorization", amit)).andReturn().getResponse().getContentAsString();
        assertThat((java.util.List<String>) JsonPath.read(mine, "$[*].reporter.name")).doesNotContain("Amit Shah");
    }

    @Test
    @DisplayName("admin lists are paged and filtered by the database: All SOS, Reported as fake, Users search")
    void adminListsArePaged() throws Exception {
        String admin = login(ADMIN, "Vineet@123");
        mvc.perform(get("/api/admin/cases?size=3").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/admin/cases?status=SAFE&removed=false&size=100").header("Authorization", admin))
                .andExpect(jsonPath("$[*].status").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("SAFE"))))
                .andExpect(jsonPath("$[*].removed").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is(false))));
        String flagged = mvc.perform(get("/api/admin/cases/flagged").header("Authorization", admin)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        java.util.List<Integer> flags = JsonPath.read(flagged, "$[*].flagCount");
        assertThat(flags).isNotEmpty().isSortedAccordingTo(java.util.Comparator.reverseOrder());
        mvc.perform(get("/api/admin/users?q=AMIT").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Amit Shah")).andExpect(jsonPath("$[0].reports").isNumber());
        mvc.perform(get("/api/admin/users?size=2&page=1").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(2));
        // on the public demo a real person can't be found by email (it is hidden there), only by name
        newAccount("Hidden Person", "find.me.by.mail@example.com", "9811111130");
        mvc.perform(get("/api/admin/users?q=find.me.by.mail").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/admin/users?q=hidden per").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].verified").value(true));
        // by phone: a sample account by a part of its number; a real person on the demo only by the whole number
        mvc.perform(get("/api/admin/users?q=9000000002").header("Authorization", admin)).andExpect(jsonPath("$[0].name").value("Amit Shah"));
        mvc.perform(get("/api/admin/users?q=00000002").header("Authorization", admin)).andExpect(jsonPath("$[0].name").value("Amit Shah"));
        mvc.perform(get("/api/admin/users?q=9811111130").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].phone").value("98•••••130"));
        mvc.perform(get("/api/admin/users?q=98111111").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.name == 'Hidden P.')]").isEmpty());
        // someone who signed up but never entered the code is listed as not verified
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json("name", "Never Verified",
                "email", "never.verified@example.com", "phone", "9811111140", "city", "Thane", "password", "Rahul@123"))).andExpect(status().isOk());
        mvc.perform(get("/api/admin/users?q=never ver").header("Authorization", admin)).andExpect(jsonPath("$[0].verified").value(false));
    }

    @Test
    @DisplayName("photos: a small copy with ?size=thumb, kept by the browser for a year (ETag, 304), hidden when the SOS is removed")
    void photoThumbnailAndCaching() throws Exception {
        String reporter = newAccount("Rahul Sharma", "photo.reporter@example.com", "9811111131");
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(800, 600, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "jpg", out);
        String body = mvc.perform(multipart("/api/cases").file(new org.springframework.mock.web.MockMultipartFile("photo", "dog.jpg", "image/jpeg", out.toByteArray()))
                        .param("animal", "DOG").param("problem", "SICK").param("urgency", "HELP")
                        .param("latitude", "19.4100").param("longitude", "72.8100").header("Authorization", reporter))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(body, "$.case.id");
        String url = JsonPath.read(body, "$.case.photoUrl");

        // the full photo: public, kept for a year, with a name tag (ETag)
        byte[] full = mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"))
                .andExpect(header().exists("ETag")).andReturn().getResponse().getContentAsByteArray();
        // the small copy: a JPEG with its own tag, much smaller
        var small = mvc.perform(get(url + "?size=thumb")).andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable")).andReturn().getResponse();
        assertThat(small.getContentAsByteArray().length).isLessThan(full.length);
        // "I already have it": 304 and no bytes
        mvc.perform(get(url + "?size=thumb").header("If-None-Match", small.getHeader("ETag")))
                .andExpect(status().isNotModified()).andExpect(content().bytes(new byte[0]));

        // the admin removes the SOS: the photo is gone for everyone but the reporter and the admin, and is not kept
        String admin = login(ADMIN, "Vineet@123");
        mvc.perform(put("/api/admin/cases/{id}/remove", id).header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(json("reason", "testing photos"))).andExpect(status().isOk());
        mvc.perform(get(url)).andExpect(status().isNotFound());
        mvc.perform(get(url + "?size=thumb").header("If-None-Match", small.getHeader("ETag"))).andExpect(status().isNotFound());
        mvc.perform(get(url).header("Authorization", reporter)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"));
        // restore: live again, and the reason it was once removed is kept as history
        mvc.perform(put("/api/admin/cases/{id}/restore", id).header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.removed").value(false)).andExpect(jsonPath("$.removedReason").value("testing photos"));
        mvc.perform(get(url)).andExpect(status().isOk());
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
