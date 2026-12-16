package com.neelkanthgym.crm.website;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.FakeCloudinaryConfig;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

abstract class WebsiteTestSupport extends IntegrationTest {

    protected ResultActions addPhoto(Staff caller, String name, UUID locationId, String caption) throws Exception {
        Map<String, Object> body = map("upload", FakeCloudinaryConfig.receipt("neelkanthgym/gallery/" + name),
                "width", 1600, "height", 900, "bytes", 245_000, "format", "JPG", "caption", caption,
                "altText", "Alt " + name, "published", true);
        body.put("locationId", locationId);
        return mvc.perform(post("/api/v1/gallery").header(HttpHeaders.AUTHORIZATION, bearer(caller))
                .contentType(MediaType.APPLICATION_JSON).content(body(body)));
    }

    protected String idOf(ResultActions r) throws Exception {
        return jsonMapper.readTree(r.andReturn().getResponse().getContentAsString()).get("id").asString();
    }

    protected Staff noticeManager(com.neelkanthgym.crm.location.Location... l) {
        return locationAdmin(l);
    }

    protected Staff withoutWebsiteRights(Staff s) {
        for (Permission p : new Permission[] {Permission.WEBSITE_MANAGE, Permission.NOTICE_MANAGE}) {
            jdbc.update("insert into staff_permission_override (staff_id, permission, granted) values (?, ?, false)", s.getId(), p.name());
        }
        cacheManager.getCache(com.neelkanthgym.crm.config.CacheConfig.STAFF_PRINCIPALS).evict(s.getId());
        return s;
    }
}
