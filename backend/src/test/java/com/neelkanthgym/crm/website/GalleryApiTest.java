package com.neelkanthgym.crm.website;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.FakeCloudinaryConfig;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class GalleryApiTest extends WebsiteTestSupport {

    @Test
    void uploadTicketNeedsWebsitePermissionForTheGalleryButNotForOwnPhoto() throws Exception {
        Staff trainer = trainer(lnx);
        mvc.perform(post("/api/v1/media/upload-ticket").header(HttpHeaders.AUTHORIZATION, bearer(trainer))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"GALLERY\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/media/upload-ticket").header(HttpHeaders.AUTHORIZATION, bearer(trainer))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"STAFF_PHOTO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folder").value("neelkanthgym/staff"))
                .andExpect(jsonPath("$.cloudName").value("testcloud"))
                .andExpect(jsonPath("$.signature").isNotEmpty())
                .andExpect(jsonPath("$.apiSecret").doesNotExist());
        mvc.perform(post("/api/v1/media/upload-ticket").header(HttpHeaders.AUTHORIZATION, bearer(locationAdmin(lnx)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"GALLERY\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.folder").value("neelkanthgym/gallery"));
        mvc.perform(post("/api/v1/media/upload-ticket").contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"GALLERY\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void locationAdminAddsAPhotoToTheirBranchAndItGetsAnImageAddress() throws Exception {
        Staff admin = locationAdmin(lnx);
        addPhoto(admin, "a1", lnx.getId(), "  Free weights  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.caption").value("Free weights"))
                .andExpect(jsonPath("$.format").value("jpg"))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.urls.thumb").value("https://res.cloudinary.com/testcloud/image/upload/f_auto,q_auto,c_fill,g_auto,w_480,h_360/neelkanthgym/gallery/a1"));
    }

    @Test
    void aForgedOrWrongFolderUploadIsRejected() throws Exception {
        Staff admin = locationAdmin(lnx);
        Map<String, Object> forged = map("upload", map("publicId", "neelkanthgym/gallery/x", "version", 1, "signature", "abc"),
                "published", true);
        forged.put("locationId", lnx.getId());
        mvc.perform(post("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(body(forged)))
                .andExpect(status().isUnprocessableEntity());
        Map<String, Object> staffFolder = map("upload", FakeCloudinaryConfig.receipt("neelkanthgym/staff/p"), "published", true);
        staffFolder.put("locationId", lnx.getId());
        mvc.perform(post("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(body(staffFolder)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void theSamePhotoCannotBeRegisteredTwice() throws Exception {
        Staff admin = locationAdmin(lnx);
        addPhoto(admin, "dup", lnx.getId(), null).andExpect(status().isCreated());
        addPhoto(admin, "dup", lnx.getId(), null).andExpect(status().isConflict());
    }

    @Test
    void branchScopingAndGymWidePhotosBelongToTheOwner() throws Exception {
        Staff admin = locationAdmin(lnx);
        Staff owner = superAdmin();
        addPhoto(admin, "m1", mdv.getId(), null).andExpect(status().isForbidden());
        addPhoto(admin, "w1", null, null).andExpect(status().isForbidden());
        String gymWide = idOf(addPhoto(owner, "w2", null, "Reception").andExpect(status().isCreated()));
        String mdvPhoto = idOf(addPhoto(owner, "m2", mdv.getId(), null).andExpect(status().isCreated()));
        addPhoto(admin, "l1", lnx.getId(), null).andExpect(status().isCreated());

        // the admin sees their own branch and the gym-wide photo (read only), not the other branch
        mvc.perform(get("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].editable").value(false))
                .andExpect(jsonPath("$[1].editable").value(true));
        mvc.perform(put("/api/v1/gallery/" + gymWide).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"published\":false}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/gallery/" + mdvPhoto).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void trainersAndStaffWithoutThePermissionAreRefused() throws Exception {
        mvc.perform(get("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(trainer(lnx)))).andExpect(status().isForbidden());
        Staff stripped = withoutWebsiteRights(locationAdmin(lnx));
        mvc.perform(get("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(stripped))).andExpect(status().isForbidden());
    }

    @Test
    void updateChangesDetailsAndCannotMovePhotosToAnotherBranch() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = idOf(addPhoto(admin, "u1", lnx.getId(), "Old"));
        mvc.perform(put("/api/v1/gallery/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("caption", "New", "altText", "A bench", "published", false, "locationId", lnx.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caption").value("New"))
                .andExpect(jsonPath("$.published").value(false));
        mvc.perform(put("/api/v1/gallery/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("published", true, "locationId", mdv.getId()))))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/gallery/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("caption", "x".repeat(201), "published", true))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reorderKeepsUnlistedPhotosInPlace() throws Exception {
        Staff owner = superAdmin();
        String a = idOf(addPhoto(owner, "o1", lnx.getId(), "A"));
        String b = idOf(addPhoto(owner, "o2", mdv.getId(), "B"));
        String c = idOf(addPhoto(owner, "o3", lnx.getId(), "C"));
        String d = idOf(addPhoto(owner, "o4", lnx.getId(), "D"));

        // reverse only the LNX photos: a,c,d -> d,c,a ; b stays in second place
        mvc.perform(post("/api/v1/gallery/reorder").header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(body(map("ids", List.of(d, c, a)))))
                .andExpect(status().isOk());
        String json = mvc.perform(get("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andReturn().getResponse().getContentAsString();
        List<String> captions = jsonMapper.readTree(json).valueStream().map(n -> n.get("caption").asString()).toList();
        assertThat(captions).containsExactly("D", "B", "C", "A");
        assertThat(b).isNotBlank();
    }

    @Test
    void deleteRemovesTheRowAndTheCloudinaryFile() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = idOf(addPhoto(admin, "del1", lnx.getId(), null));
        mvc.perform(delete("/api/v1/gallery/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        assertThat(FakeCloudinaryConfig.DESTROYED).containsExactly("neelkanthgym/gallery/del1");
        mvc.perform(get("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(jdbc.queryForObject("select count(*) from audit_log where action = 'GALLERY_IMAGE_DELETED'", Long.class)).isEqualTo(1L);
    }

    @Test
    void aBranchWithWebsitePhotosCannotBeDeleted() throws Exception {
        Staff owner = superAdmin();
        com.neelkanthgym.crm.location.Location extra = new com.neelkanthgym.crm.location.Location();
        extra.setName("Extra");
        extra.setCode("EXT");
        extra.setAddressLine("Somewhere");
        locationRepository.saveAndFlush(extra);
        addPhoto(owner, "ext1", extra.getId(), null).andExpect(status().isCreated());
        mvc.perform(delete("/api/v1/locations/" + extra.getId()).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("website photos or notices")));
    }
}
