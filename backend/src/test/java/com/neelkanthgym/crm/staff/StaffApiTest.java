package com.neelkanthgym.crm.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.security.Role;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class StaffApiTest extends IntegrationTest {

    private ResultActions create(Staff caller, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/v1/staff").header(HttpHeaders.AUTHORIZATION, bearer(caller))
                .contentType(MediaType.APPLICATION_JSON).content(body(body)));
    }

    private Map<String, Object> validBody() {
        return map("username", "Rohit_K", "phone", "98111 22233", "email", "Rohit@Example.com",
                "roles", List.of("TRAINER"), "locationIds", List.of(lnx.getId()), "loginEnabled", true);
    }

    @Test
    void superAdminCreatesStaffWithNormalisedFields() throws Exception {
        create(superAdmin(), validBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("rohit_k"))
                .andExpect(jsonPath("$.phone").value("+919811122233"))
                .andExpect(jsonPath("$.email").value("rohit@example.com"))
                .andExpect(jsonPath("$.loginEnabled").value(true))
                .andExpect(jsonPath("$.effectivePermissions[0]").value("MEMBER_VIEW_ASSIGNED"));
    }

    @Test
    void websiteOnlyPeopleNeedNoPhoneAndGetAGeneratedUsername() throws Exception {
        Map<String, Object> body = map("fullName", "Sam Kumar", "roles", List.of("TRAINER"),
                "locationIds", List.of(lnx.getId()), "loginEnabled", false);
        create(superAdmin(), body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("sam.kumar"))
                .andExpect(jsonPath("$.phone").doesNotExist());
        // a second person with the same name, and one with a blank phone, do not collide
        body.put("phone", "  ");
        create(superAdmin(), body).andExpect(status().isCreated()).andExpect(jsonPath("$.username").value("sam.kumar2"));
        body.put("fullName", "Al");
        create(superAdmin(), body).andExpect(status().isCreated()).andExpect(jsonPath("$.username").value("staff"));
    }

    @Test
    void omittingLoginEnabledGivesAClearFieldError() throws Exception {
        Map<String, Object> body = validBody();
        body.remove("loginEnabled");
        create(superAdmin(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("loginEnabled"));
    }

    @Test
    void emailIsOptionalWhenLoginIsNotEnabled() throws Exception {
        Map<String, Object> body = validBody();
        body.remove("email");
        body.put("loginEnabled", false);
        create(superAdmin(), body).andExpect(status().isCreated()).andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void enablingLoginWithoutEmailIsRejected() throws Exception {
        Map<String, Object> body = validBody();
        body.remove("email");
        create(superAdmin(), body)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    void nonSuperAdminNeedsAtLeastOneLocation() throws Exception {
        Map<String, Object> body = validBody();
        body.put("locationIds", List.of());
        create(superAdmin(), body).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unknownLocationIsRejected() throws Exception {
        Map<String, Object> body = validBody();
        body.put("locationIds", List.of(UUID.randomUUID()));
        create(superAdmin(), body).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void duplicateUsernamePhoneAndEmailAreRejected() throws Exception {
        var sa = superAdmin();
        create(sa, validBody()).andExpect(status().isCreated());

        Map<String, Object> sameUsername = validBody();
        sameUsername.put("phone", "9000000001");
        sameUsername.put("email", "other@example.com");
        create(sa, sameUsername).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Username is already in use"));

        Map<String, Object> samePhone = validBody();
        samePhone.put("username", "someone.else");
        samePhone.put("phone", "+91 98111-22233");
        samePhone.put("email", "other2@example.com");
        create(sa, samePhone).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Phone number is already in use"));

        Map<String, Object> sameEmail = validBody();
        sameEmail.put("username", "someone.else");
        sameEmail.put("phone", "9000000002");
        sameEmail.put("email", "ROHIT@example.com");
        create(sa, sameEmail).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Email is already in use"));
    }

    @Test
    void locationAdminAndTrainerCannotCreateStaff() throws Exception {
        create(locationAdmin(lnx), validBody()).andExpect(status().isForbidden());
        create(trainer(lnx), validBody()).andExpect(status().isForbidden());
    }

    @Test
    void profileCanBeUpdatedAndFreesOldValues() throws Exception {
        var sa = superAdmin();
        String id = jsonMapper.readTree(create(sa, validBody()).andReturn().getResponse().getContentAsString())
                .get("id").asString();

        mvc.perform(put("/api/v1/staff/" + id + "/profile").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("username", "rohit.kumar", "phone", "9811122244", "email", "rohit@example.com",
                                "fullName", "Rohit Kumar", "bio", "Strength coach",
                                "photoUrl", "https://res.cloudinary.com/x/rohit.webp"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("rohit.kumar"))
                .andExpect(jsonPath("$.fullName").value("Rohit Kumar"))
                .andExpect(jsonPath("$.photoUrl").value("https://res.cloudinary.com/x/rohit.webp"));

        // old username and phone are free again
        Map<String, Object> reuse = validBody();
        reuse.put("email", "new@example.com");
        create(sa, reuse).andExpect(status().isCreated());
    }

    @Test
    void photoUrlMustBeHttps() throws Exception {
        var sa = superAdmin();
        mvc.perform(put("/api/v1/staff/" + sa.getId() + "/profile").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("username", "root", "phone", "9811100000", "photoUrl", "http://insecure/x.jpg"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void accessUpdateChangesRolesLocationsAndOverrides() throws Exception {
        var sa = superAdmin();
        var target = trainer(lnx);
        mvc.perform(put("/api/v1/staff/" + target.getId() + "/access").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("roles", List.of("LOCATION_ADMIN", "TRAINER"),
                                "locationIds", List.of(lnx.getId(), mdv.getId()),
                                "loginEnabled", true, "active", true,
                                "permissionOverrides", Map.of("PAYMENT_VOID", true, "DISCOUNT_APPLY", false)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(2))
                .andExpect(jsonPath("$.locationIds.length()").value(2))
                .andExpect(jsonPath("$.effectivePermissions[?(@ == 'PAYMENT_VOID')]").exists())
                .andExpect(jsonPath("$.effectivePermissions[?(@ == 'DISCOUNT_APPLY')]").doesNotExist());
    }

    @Test
    void changedPermissionsTakeEffectImmediately() throws Exception {
        var sa = superAdmin();
        var admin = locationAdmin(lnx);
        // location admin can read the staff list (STAFF_VIEW) ...
        mvc.perform(get("/api/v1/staff").header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isOk());

        mvc.perform(put("/api/v1/staff/" + admin.getId() + "/access").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("roles", List.of("LOCATION_ADMIN"), "locationIds", List.of(lnx.getId()),
                                "loginEnabled", true, "active", true, "permissionOverrides", Map.of("STAFF_VIEW", false)))))
                .andExpect(status().isOk());

        // ... until SuperAdmin revokes it
        mvc.perform(get("/api/v1/staff").header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isForbidden());
    }

    @Test
    void deactivatedStaffTokenStopsWorkingAtOnce() throws Exception {
        var sa = superAdmin();
        var admin = locationAdmin(lnx);
        String token = bearer(admin);
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isOk());

        mvc.perform(put("/api/v1/staff/" + admin.getId() + "/access").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("roles", List.of("LOCATION_ADMIN"), "locationIds", List.of(lnx.getId()),
                                "loginEnabled", true, "active", false))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isUnauthorized());
    }

    @Test
    void cannotRemoveOwnSuperAdminAccessOrDeleteSelf() throws Exception {
        var sa = superAdmin();
        superAdmin(); // a second one exists, so only the self-guard applies
        mvc.perform(put("/api/v1/staff/" + sa.getId() + "/access").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("roles", List.of("TRAINER"), "locationIds", List.of(lnx.getId()),
                                "loginEnabled", true, "active", true))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(delete("/api/v1/staff/" + sa.getId()).header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void lastSuperAdminCannotBeDeactivatedOrDeleted() throws Exception {
        var sa = superAdmin();
        var other = locationAdmin(lnx);
        // give 'other' SuperAdmin powers via override so they can try to remove the only SuperAdmin
        override(other, com.neelkanthgym.crm.security.Permission.STAFF_MANAGE, true);

        mvc.perform(delete("/api/v1/staff/" + sa.getId()).header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("At least one active SuperAdmin who can sign in must remain"));
        mvc.perform(put("/api/v1/staff/" + sa.getId() + "/access").header(HttpHeaders.AUTHORIZATION, bearer(other))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("roles", List.of("SUPER_ADMIN"), "loginEnabled", true, "active", false))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deleteIsSoftAndFreesUsernamePhoneAndEmail() throws Exception {
        var sa = superAdmin();
        String id = jsonMapper.readTree(create(sa, validBody()).andReturn().getResponse().getContentAsString())
                .get("id").asString();

        mvc.perform(delete("/api/v1/staff/" + id).header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/staff/" + id).header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isNotFound());

        Integer stillThere = jdbc.queryForObject("SELECT count(*) FROM staff WHERE id = ?::uuid AND deleted_at IS NOT NULL",
                Integer.class, id);
        assertThat(stillThere).isEqualTo(1);

        create(sa, validBody()).andExpect(status().isCreated());
    }

    @Test
    void staffCanEditOwnProfileButNotTheirAccess() throws Exception {
        var t = trainer(lnx);
        mvc.perform(put("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, bearer(t))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("fullName", "Sam Trainer", "bio", "Hello"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Sam Trainer"))
                .andExpect(jsonPath("$.roles[0]").value("TRAINER"));

        mvc.perform(put("/api/v1/staff/" + t.getId() + "/access").header(HttpHeaders.AUTHORIZATION, bearer(t))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("roles", List.of("SUPER_ADMIN"), "loginEnabled", true, "active", true))))
                .andExpect(status().isForbidden());
    }

    @Test
    void locationAdminListsOnlyStaffAtTheirLocation() throws Exception {
        var admin = locationAdmin(lnx);
        var mine = trainer(lnx);
        var theirs = trainer(mdv);
        mvc.perform(get("/api/v1/staff").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == '" + mine.getId() + "')]").exists())
                .andExpect(jsonPath("$.content[?(@.id == '" + theirs.getId() + "')]").doesNotExist());
        mvc.perform(get("/api/v1/staff/" + theirs.getId()).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void trainerCanReadSelfButNotOthersOrTheList() throws Exception {
        var t = trainer(lnx);
        var other = trainer(lnx);
        mvc.perform(get("/api/v1/staff/" + t.getId()).header(HttpHeaders.AUTHORIZATION, bearer(t))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/staff/" + other.getId()).header(HttpHeaders.AUTHORIZATION, bearer(t))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/staff").header(HttpHeaders.AUTHORIZATION, bearer(t))).andExpect(status().isForbidden());
    }

    @Test
    void searchFiltersByTextRoleAndPaginates() throws Exception {
        var sa = superAdmin();
        for (int i = 0; i < 5; i++) {
            trainer(lnx);
        }
        locationAdmin(mdv);
        mvc.perform(get("/api/v1/staff").param("role", Role.TRAINER.name()).param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));
        mvc.perform(get("/api/v1/staff").param("q", "no-such-person").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void pageSizeIsCapped() throws Exception {
        mvc.perform(get("/api/v1/staff").param("size", "100000").header(HttpHeaders.AUTHORIZATION, bearer(superAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }
}
