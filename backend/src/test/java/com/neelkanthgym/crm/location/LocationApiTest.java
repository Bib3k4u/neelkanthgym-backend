package com.neelkanthgym.crm.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class LocationApiTest extends IntegrationTest {

    private static Object createBody(String name, String code) {
        return map("name", name, "code", code, "addressLine", "12 Main Road", "city", "Delhi", "pincode", "110092",
                "phone", "98100 00001");
    }

    @Test
    void migrationSeedsTheTwoExistingBranches() {
        assertThat(lnx.getName()).isEqualTo("Laxmi Nagar");
        assertThat(mdv.getName()).isEqualTo("Madhu Vihar");
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/locations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void superAdminCreatesUpdatesAndDeactivates() throws Exception {
        Staff sa = superAdmin();
        String created = mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON).content(body(createBody("Preet Vihar", "pvh"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("PVH"))
                .andExpect(jsonPath("$.phone").value("+919810000001"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        String id = jsonMapper.readTree(created).get("id").asString();

        mvc.perform(put("/api/v1/locations/" + id).header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("name", "Preet Vihar East", "addressLine", "New address"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Preet Vihar East"))
                .andExpect(jsonPath("$.code").value("PVH"));

        mvc.perform(post("/api/v1/locations/" + id + "/deactivate").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        Integer auditRows = jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE entity_type = 'LOCATION' AND entity_id = ?::uuid", Integer.class, id);
        assertThat(auditRows).isEqualTo(3);
    }

    @Test
    void countryDefaultsToIndiaAndIndianPincodeMustBeSixDigits() throws Exception {
        Staff sa = superAdmin();
        mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON).content(body(createBody("Default Country", "DFC"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.country").value("India"));

        mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("name", "Bad Pin", "code", "BDP", "addressLine", "a", "country", "India",
                                "pincode", "AB12CD"))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("name", "Dubai Branch", "code", "DXB", "addressLine", "Marina",
                                "country", "United Arab Emirates", "state", "Dubai", "city", "Dubai",
                                "pincode", "00000", "phone", "+971 50 123 4567"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.country").value("United Arab Emirates"))
                .andExpect(jsonPath("$.phone").value("+971501234567"));
    }

    @Test
    void unusedLocationCanBeDeletedWithItsPricing() throws Exception {
        Staff sa = superAdmin();
        String created = mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON).content(body(createBody("Trial Branch", "TRL"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = jsonMapper.readTree(created).get("id").asString();
        mvc.perform(put("/api/v1/locations/" + id + "/fees").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON).content(body(map("joiningFeePaise", 50000))))
                .andExpect(status().isOk());

        mvc.perform(delete("/api/v1/locations/" + id).header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/locations/" + id).header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM location_fee WHERE location_id = ?::uuid", Integer.class, id))
                .isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE action = 'LOCATION_DELETED' AND entity_id = ?::uuid", Integer.class, id))
                .isEqualTo(1);
    }

    @Test
    void locationWithStaffCannotBeDeletedAndOnlySuperAdminMayTry() throws Exception {
        Staff sa = superAdmin();
        locationAdmin(lnx);
        mvc.perform(delete("/api/v1/locations/" + lnx.getId()).header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("staff member")));

        mvc.perform(delete("/api/v1/locations/" + mdv.getId()).header(HttpHeaders.AUTHORIZATION, bearer(locationAdmin(mdv))))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateCodeOrNameIsRejected() throws Exception {
        Staff sa = superAdmin();
        mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON).content(body(createBody("Another", "lnx"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_VALUE"));
        mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON).content(body(createBody("laxmi nagar", "ZZZ"))))
                .andExpect(status().isConflict());
    }

    @Test
    void validationErrorsListTheFields() throws Exception {
        mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(superAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("name", "", "code", "x", "addressLine", "a", "pincode", "12"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    void locationAdminCannotCreateAndOnlySeesOwnLocation() throws Exception {
        Staff admin = locationAdmin(lnx);
        mvc.perform(post("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(body(createBody("Nope", "NOP"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(get("/api/v1/locations").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("LNX"));

        mvc.perform(get("/api/v1/locations/" + mdv.getId()).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isForbidden());
    }
}
