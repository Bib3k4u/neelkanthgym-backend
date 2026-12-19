package com.neelkanthgym.crm.website;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.FakeCloudinaryConfig;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class StaffPhotoAndPublicApiTest extends WebsiteTestSupport {

    private ResultActions setPhoto(String path, Staff caller, String publicId) throws Exception {
        return mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, bearer(caller))
                .contentType(MediaType.APPLICATION_JSON).content(body(FakeCloudinaryConfig.receipt(publicId))));
    }

    private ResultActions website(Staff caller, Staff target, boolean show, String title, Integer order) throws Exception {
        return website(caller, target, show, title, order, null);
    }

    private ResultActions website(Staff caller, Staff target, boolean show, String title, Integer order, Boolean owner) throws Exception {
        Map<String, Object> m = map("showOnWebsite", show, "title", title);
        m.put("order", order);
        m.put("owner", owner);
        return mvc.perform(put("/api/v1/staff/" + target.getId() + "/website").header(HttpHeaders.AUTHORIZATION, bearer(caller))
                .contentType(MediaType.APPLICATION_JSON).content(body(m)));
    }

    @Test
    void websiteManagersCanRenameAPersonThroughTheWebsiteEndpoint() throws Exception {
        Staff t = trainer(lnx);
        mvc.perform(put("/api/v1/staff/" + t.getId() + "/website").header(HttpHeaders.AUTHORIZATION, bearer(superAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("fullName", "  Hemant Verma ", "showOnWebsite", true, "title", "Instructor"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Hemant Verma"));
        // omitted name leaves it alone
        website(superAdmin(), t, true, "Instructor", null).andExpect(jsonPath("$.fullName").value("Hemant Verma"));
    }

    @Test
    void staffUploadTheirOwnPhotoAndReplacingItRemovesTheOldFile() throws Exception {
        Staff t = trainer(lnx);
        setPhoto("/api/v1/me/photo", t, "neelkanthgym/staff/first")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUploaded").value(true))
                .andExpect(jsonPath("$.photoUrl").value("https://res.cloudinary.com/testcloud/image/upload/f_auto,q_auto,c_fill,g_face,w_320,h_320/neelkanthgym/staff/first"));
        assertThat(FakeCloudinaryConfig.DESTROYED).isEmpty();

        setPhoto("/api/v1/me/photo", t, "neelkanthgym/staff/second").andExpect(status().isOk());
        assertThat(FakeCloudinaryConfig.DESTROYED).containsExactly("neelkanthgym/staff/first");

        mvc.perform(delete("/api/v1/me/photo").header(HttpHeaders.AUTHORIZATION, bearer(t)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUploaded").value(false)).andExpect(jsonPath("$.photoUrl").doesNotExist());
        assertThat(FakeCloudinaryConfig.DESTROYED).containsExactly("neelkanthgym/staff/first", "neelkanthgym/staff/second");
    }

    @Test
    void aPhotoUploadedForTheGalleryOrForgedCannotBecomeAStaffPhoto() throws Exception {
        Staff t = trainer(lnx);
        setPhoto("/api/v1/me/photo", t, "neelkanthgym/gallery/x").andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/v1/me/photo").header(HttpHeaders.AUTHORIZATION, bearer(t)).contentType(MediaType.APPLICATION_JSON)
                .content(body(map("publicId", "neelkanthgym/staff/y", "version", 1, "signature", "bad")))).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void twoPeopleCannotShareOneUploadedFile() throws Exception {
        Staff a = trainer(lnx);
        Staff b = trainer(lnx);
        setPhoto("/api/v1/me/photo", a, "neelkanthgym/staff/shared").andExpect(status().isOk());
        setPhoto("/api/v1/me/photo", b, "neelkanthgym/staff/shared").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void whoMayChangeSomeoneElsesPhoto() throws Exception {
        Staff t = trainer(lnx);
        Staff otherBranchAdmin = locationAdmin(mdv);
        Staff sameBranchAdmin = locationAdmin(lnx);
        Staff otherTrainer = trainer(lnx);
        setPhoto("/api/v1/staff/" + t.getId() + "/photo", otherTrainer, "neelkanthgym/staff/p1").andExpect(status().isForbidden());
        setPhoto("/api/v1/staff/" + t.getId() + "/photo", otherBranchAdmin, "neelkanthgym/staff/p2").andExpect(status().isForbidden());
        setPhoto("/api/v1/staff/" + t.getId() + "/photo", sameBranchAdmin, "neelkanthgym/staff/p3").andExpect(status().isOk());
        setPhoto("/api/v1/staff/" + t.getId() + "/photo", superAdmin(), "neelkanthgym/staff/p4").andExpect(status().isOk());
        mvc.perform(delete("/api/v1/staff/" + t.getId() + "/photo").header(HttpHeaders.AUTHORIZATION, bearer(otherTrainer)))
                .andExpect(status().isForbidden());
    }

    @Test
    void pastedLinksStillWorkButNeverTouchAnUploadedPhotoUnlessChanged() throws Exception {
        Staff owner = superAdmin();
        Staff t = trainer(lnx);
        setPhoto("/api/v1/staff/" + t.getId() + "/photo", owner, "neelkanthgym/staff/keep").andExpect(status().isOk());
        Map<String, Object> profile = map("username", t.getUsername(), "phone", t.getPhone(), "email", t.getEmail(), "fullName", "Rohit");
        mvc.perform(put("/api/v1/staff/" + t.getId() + "/profile").header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(body(profile)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUploaded").value(true));
        assertThat(FakeCloudinaryConfig.DESTROYED).isEmpty();

        profile.put("photoUrl", "https://example.com/me.jpg");
        mvc.perform(put("/api/v1/staff/" + t.getId() + "/profile").header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(body(profile)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUploaded").value(false))
                .andExpect(jsonPath("$.photoUrl").value("https://example.com/me.jpg"));
        assertThat(FakeCloudinaryConfig.DESTROYED).containsExactly("neelkanthgym/staff/keep");
    }

    @Test
    void publicTeamShowsOnlyChosenPeopleAndNothingPrivate() throws Exception {
        Staff owner = superAdmin();
        Staff lnxTrainer = trainer(lnx);
        Staff mdvTrainer = trainer(mdv);
        Staff hidden = trainer(lnx);
        for (Staff s : new Staff[] {owner, lnxTrainer, mdvTrainer, hidden}) {
            s.setFullName("Person " + Integer.toHexString(System.identityHashCode(s)));
            s.setBio("Short bio");
            staffRepository.saveAndFlush(s);
        }
        setPhoto("/api/v1/staff/" + lnxTrainer.getId() + "/photo", owner, "neelkanthgym/staff/t1").andExpect(status().isOk());
        website(owner, owner, true, "Founder", 1, true).andExpect(status().isOk()).andExpect(jsonPath("$.owner").value(true));
        website(owner, lnxTrainer, true, "Head Trainer", 5).andExpect(status().isOk()).andExpect(jsonPath("$.showOnWebsite").value(true));
        website(owner, mdvTrainer, true, null, null).andExpect(status().isOk());

        String json = mvc.perform(get("/api/v1/public/team?location=LNX").header("X-Website-Key", "test-website-key"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("max-age=60")))
                .andExpect(jsonPath("$.team.length()").value(2))
                .andExpect(jsonPath("$.team[0].title").value("Founder"))
                .andExpect(jsonPath("$.team[0].owner").value(true))
                .andExpect(jsonPath("$.team[1].owner").value(false))
                .andExpect(jsonPath("$.team[1].title").value("Head Trainer"))
                .andExpect(jsonPath("$.team[1].photoLarge").value(org.hamcrest.Matchers.containsString("w_600,h_750")))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain(lnxTrainer.getPhone()).doesNotContain(lnxTrainer.getEmail())
                .doesNotContain(lnxTrainer.getUsername()).doesNotContain(lnxTrainer.getId().toString());
        mvc.perform(get("/api/v1/public/team?location=MDV").header("X-Website-Key", "test-website-key")).andExpect(jsonPath("$.team.length()").value(2));
        mvc.perform(get("/api/v1/public/team").header("X-Website-Key", "test-website-key")).andExpect(jsonPath("$.team.length()").value(3));
    }

    @Test
    void showingSomeoneNeedsAFullNameAndOnlyWebsiteManagersOfTheirBranchMayDoIt() throws Exception {
        Staff t = trainer(lnx);
        website(superAdmin(), t, true, "Coach", null).andExpect(status().isUnprocessableEntity());
        t.setFullName("Coach Kumar");
        staffRepository.saveAndFlush(t);
        website(trainer(lnx), t, true, "Coach", null).andExpect(status().isForbidden());
        website(locationAdmin(mdv), t, true, "Coach", null).andExpect(status().isForbidden());
        website(locationAdmin(lnx), t, true, "Coach", null).andExpect(status().isOk());
        website(superAdmin(), t, false, "", null).andExpect(status().isOk());
        mvc.perform(get("/api/v1/public/team?location=LNX").header("X-Website-Key", "test-website-key")).andExpect(jsonPath("$.team.length()").value(0));
    }

    @Test
    void inactiveStaffDisappearFromTheWebsite() throws Exception {
        Staff t = trainer(lnx);
        t.setFullName("Gone Soon");
        t.setShowOnWebsite(true);
        staffRepository.saveAndFlush(t);
        mvc.perform(get("/api/v1/public/team?location=LNX").header("X-Website-Key", "test-website-key")).andExpect(jsonPath("$.team.length()").value(1));
        Staff fresh = staffRepository.findById(t.getId()).orElseThrow();
        fresh.setActive(false);
        staffRepository.saveAndFlush(fresh);
        mvc.perform(get("/api/v1/public/team?location=LNX").header("X-Website-Key", "test-website-key")).andExpect(jsonPath("$.team.length()").value(0));
    }

    @Test
    void publicGalleryListsOnlyPublishedPhotosForTheBranchAndExposesNoIds() throws Exception {
        Staff owner = superAdmin();
        addPhoto(owner, "g1", lnx.getId(), "Cardio").andExpect(status().isCreated());
        addPhoto(owner, "g2", mdv.getId(), "Madhu Vihar").andExpect(status().isCreated());
        addPhoto(owner, "g3", null, "Everywhere").andExpect(status().isCreated());
        String hidden = idOf(addPhoto(owner, "g4", lnx.getId(), "Hidden draft"));
        mvc.perform(put("/api/v1/gallery/" + hidden).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                .contentType(MediaType.APPLICATION_JSON).content(body(map("published", false, "locationId", lnx.getId())))).andExpect(status().isOk());

        String json = mvc.perform(get("/api/v1/public/gallery?location=LNX").header("X-Website-Key", "test-website-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(2))
                .andExpect(jsonPath("$.images[0].caption").value("Cardio"))
                .andExpect(jsonPath("$.images[0].urls.full").value(org.hamcrest.Matchers.startsWith("https://res.cloudinary.com/testcloud/")))
                .andExpect(jsonPath("$.images[1].location").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("\"id\"").doesNotContain("publicId").doesNotContain("Hidden draft");
        mvc.perform(get("/api/v1/public/gallery").header("X-Website-Key", "test-website-key")).andExpect(jsonPath("$.images.length()").value(3));
    }

    @Test
    void publicEndpointsNeedNoSignInAndAllowTheWebsiteOriginOnly() throws Exception {
        mvc.perform(get("/api/v1/public/gallery").header("X-Website-Key", "test-website-key").header(HttpHeaders.ORIGIN, "https://neelkanthgym.in"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://neelkanthgym.in"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
        mvc.perform(get("/api/v1/public/notices").header("X-Website-Key", "test-website-key").header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden());
        mvc.perform(options("/api/v1/public/team").header(HttpHeaders.ORIGIN, "https://neelkanthgym.in")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk());
        // the admin API is not open to the website
        mvc.perform(options("/api/v1/gallery").header(HttpHeaders.ORIGIN, "https://neelkanthgym.in")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/gallery")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicEndpointsRequireTheWebsiteKey() throws Exception {
        mvc.perform(get("/api/v1/public/team")).andExpect(status().isUnauthorized())
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(get("/api/v1/public/gallery").header("X-Website-Key", "wrong")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/public/notices").header("X-Website-Key", "")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/public/notices").header("X-Website-Key", "test-website-key")).andExpect(status().isOk());
        // the browser preflight for the key header is allowed for the website origin only
        mvc.perform(options("/api/v1/public/team").header(HttpHeaders.ORIGIN, "https://neelkanthgym.in")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "x-website-key"))
                .andExpect(status().isOk());
    }

    @Test
    void thereIsOneOwnerAndItIsNotJustAnySuperAdmin() throws Exception {
        Staff first = superAdmin();
        Staff second = superAdmin();
        for (Staff s : new Staff[] {first, second}) {
            jdbc.update("update staff set full_name = ? where id = ?", "Person " + s.getUsername(), s.getId());
        }
        website(first, first, true, "Owner", 1, true).andExpect(jsonPath("$.owner").value(true));
        // the other SuperAdmin shows on the website only when chosen, and is not the owner
        website(first, second, true, "Partner", 2).andExpect(jsonPath("$.owner").value(false));
        String team = mvc.perform(get("/api/v1/public/team?location=LNX").header("X-Website-Key", "test-website-key"))
                .andReturn().getResponse().getContentAsString();
        assertThat(team).contains("\"owner\":true");
        assertThat(team.split("\"owner\":true", -1).length - 1).isEqualTo(1);
        // naming a new owner moves the title
        website(first, second, true, "Owner", 1, true).andExpect(jsonPath("$.owner").value(true));
        mvc.perform(get("/api/v1/staff/" + first.getId()).header(HttpHeaders.AUTHORIZATION, bearer(first)))
                .andExpect(jsonPath("$.owner").value(false));
        // a branch admin cannot name the owner
        Staff admin = locationAdmin(lnx);
        jdbc.update("update staff set full_name = 'Branch Admin' where id = ?", admin.getId());
        website(admin, admin, true, "Boss", 3, true).andExpect(status().isForbidden());
    }

    @Test
    void draggingStaffSetsTheOrderOnTheWebsiteAndTheOwnerAlwaysLeads() throws Exception {
        Staff owner = superAdmin();
        Staff a = trainer(lnx);
        Staff b = trainer(lnx);
        Staff c = trainer(lnx);
        int n = 0;
        for (Staff s : new Staff[] {owner, a, b, c}) {
            jdbc.update("update staff set full_name = ? where id = ?", "Person " + (n++), s.getId());
        }
        website(owner, owner, true, "Owner", 500, true).andExpect(status().isOk());
        for (Staff s : new Staff[] {a, b, c}) {
            website(owner, s, true, "Coach", null).andExpect(status().isOk());
        }
        mvc.perform(put("/api/v1/staff/website-order").header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("staffIds", java.util.List.of(c.getId(), a.getId(), b.getId())))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/public/team?location=LNX").header("X-Website-Key", "test-website-key"))
                .andExpect(jsonPath("$.team[0].owner").value(true))
                .andExpect(jsonPath("$.team[1].name").value("Person 3"))
                .andExpect(jsonPath("$.team[2].name").value("Person 1"))
                .andExpect(jsonPath("$.team[3].name").value("Person 2"));

        // the same person twice, or someone from another branch, is refused
        mvc.perform(put("/api/v1/staff/website-order").header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("staffIds", java.util.List.of(a.getId(), a.getId())))))
                .andExpect(status().isUnprocessableEntity());
        Staff branchAdmin = locationAdmin(lnx);
        Staff elsewhere = trainer(mdv);
        mvc.perform(put("/api/v1/staff/website-order").header(HttpHeaders.AUTHORIZATION, bearer(branchAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("staffIds", java.util.List.of(a.getId(), elsewhere.getId())))))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/staff/website-order").header(HttpHeaders.AUTHORIZATION, bearer(branchAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("staffIds", java.util.List.of(b.getId(), a.getId())))))
                .andExpect(status().isNoContent());
        mvc.perform(put("/api/v1/staff/website-order").header(HttpHeaders.AUTHORIZATION, bearer(trainer(lnx)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("staffIds", java.util.List.of(b.getId(), a.getId())))))
                .andExpect(status().isForbidden());
    }
}
