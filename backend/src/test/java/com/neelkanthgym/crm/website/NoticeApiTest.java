package com.neelkanthgym.crm.website;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.staff.Staff;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class NoticeApiTest extends WebsiteTestSupport {

    private final LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));

    private Map<String, Object> notice(String title, UUID location, LocalDate starts, LocalDate ends, boolean published) {
        Map<String, Object> m = map("title", title, "body", "Gym closed for maintenance", "kind", "CLOSURE",
                "startsOn", starts.toString(), "published", published);
        m.put("endsOn", ends == null ? null : ends.toString());
        m.put("locationId", location);
        return m;
    }

    private ResultActions create(Staff caller, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/v1/notices").header(HttpHeaders.AUTHORIZATION, bearer(caller))
                .contentType(MediaType.APPLICATION_JSON).content(body(body)));
    }

    private ResultActions publicNotices(String query) throws Exception {
        return mvc.perform(get("/api/v1/public/notices" + query).header("X-Website-Key", "test-website-key"));
    }

    @Test
    void draftIsHiddenUntilPublishedAndHiddenAgainWhenUnpublished() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = idOf(create(admin, notice("Holi closure", lnx.getId(), today, null, false))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT")));
        publicNotices("?location=LNX").andExpect(jsonPath("$.notices.length()").value(0));

        mvc.perform(post("/api/v1/notices/" + id + "/publish").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("LIVE")).andExpect(jsonPath("$.publishedAt").isNotEmpty());
        publicNotices("?location=LNX").andExpect(jsonPath("$.notices.length()").value(1))
                .andExpect(jsonPath("$.notices[0].title").value("Holi closure"))
                .andExpect(jsonPath("$.notices[0].location").value("LNX"));

        mvc.perform(post("/api/v1/notices/" + id + "/unpublish").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.status").value("DRAFT"));
        publicNotices("?location=LNX").andExpect(jsonPath("$.notices.length()").value(0));
    }

    @Test
    void dateWindowDecidesScheduledLiveAndEnded() throws Exception {
        Staff admin = locationAdmin(lnx);
        create(admin, notice("Future", lnx.getId(), today.plusDays(3), null, true)).andExpect(jsonPath("$.status").value("SCHEDULED"));
        create(admin, notice("Past", lnx.getId(), today.minusDays(5), today.minusDays(1), true)).andExpect(jsonPath("$.status").value("ENDED"));
        create(admin, notice("Last day", lnx.getId(), today.minusDays(2), today, true)).andExpect(jsonPath("$.status").value("LIVE"));
        create(admin, notice("Open ended", lnx.getId(), today.minusDays(2), null, true)).andExpect(jsonPath("$.status").value("LIVE"));

        publicNotices("?location=LNX").andExpect(jsonPath("$.notices.length()").value(2));
        mvc.perform(get("/api/v1/notices?status=ENDED").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Past"));
    }

    @Test
    void endBeforeStartIsRejected() throws Exception {
        create(locationAdmin(lnx), notice("Bad", lnx.getId(), today, today.minusDays(1), false))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void validationErrorsAreFieldLevel() throws Exception {
        Map<String, Object> m = notice("", lnx.getId(), today, null, false);
        m.put("body", "x".repeat(1001));
        create(locationAdmin(lnx), m).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void branchNoticesStayOnTheirBranchAndAllBranchNoticesBelongToTheOwner() throws Exception {
        Staff admin = locationAdmin(lnx);
        Staff owner = superAdmin();
        create(admin, notice("Mine", lnx.getId(), today, null, true)).andExpect(status().isCreated());
        create(admin, notice("Other", mdv.getId(), today, null, true)).andExpect(status().isForbidden());
        create(admin, notice("Everyone", null, today, null, true)).andExpect(status().isForbidden());
        create(owner, notice("Everyone", null, today, null, true)).andExpect(status().isCreated());
        create(owner, notice("Madhu only", mdv.getId(), today, null, true)).andExpect(status().isCreated());

        publicNotices("?location=LNX").andExpect(jsonPath("$.notices.length()").value(2));
        publicNotices("?location=MDV").andExpect(jsonPath("$.notices.length()").value(2));
        publicNotices("").andExpect(jsonPath("$.notices.length()").value(3));
        publicNotices("?location=ZZZ").andExpect(status().isNotFound());

        // the branch admin sees their own and the all-branch notice, but may not edit the latter
        mvc.perform(get("/api/v1/notices").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void editingDeletingAndPermissionChecks() throws Exception {
        Staff admin = locationAdmin(lnx);
        Staff owner = superAdmin();
        String id = idOf(create(admin, notice("Original", lnx.getId(), today, null, false)));
        mvc.perform(put("/api/v1/notices/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(body(notice("Changed", lnx.getId(), today, today.plusDays(2), false))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Changed"));

        String everyone = idOf(create(owner, notice("All", null, today, null, true)));
        mvc.perform(post("/api/v1/notices/" + everyone + "/unpublish").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/notices/" + everyone).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/notices").header(HttpHeaders.AUTHORIZATION, bearer(trainer(lnx)))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/notices/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/notices/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isNotFound());

        org.assertj.core.api.Assertions.assertThat(jdbc.queryForList("select action from audit_log where action like 'NOTICE_%' order by occurred_at, action"))
                .extracting(r -> r.get("action")).contains("NOTICE_CREATED", "NOTICE_UPDATED", "NOTICE_DELETED", "NOTICE_PUBLISHED");
    }

    @Test
    void createWithPublishTrueIsLiveImmediately() throws Exception {
        create(locationAdmin(lnx), notice("Now", lnx.getId(), today, null, true))
                .andExpect(jsonPath("$.status").value("LIVE")).andExpect(jsonPath("$.published").value(true));
    }
}
