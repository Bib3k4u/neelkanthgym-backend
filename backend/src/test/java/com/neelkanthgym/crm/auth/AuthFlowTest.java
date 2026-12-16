package com.neelkanthgym.crm.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

class AuthFlowTest extends IntegrationTest {

    private static final String COOKIE = "crm_refresh";

    private ResultActions google(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content(body(map("idToken", token))));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie(COOKIE, refreshToken)));
    }

    private String refreshCookie(MvcResult result) {
        return result.getResponse().getCookie(COOKIE).getValue();
    }

    private String accessToken(MvcResult result) throws Exception {
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
    }

    @Test
    void staffSignsInWithGoogleAndUsesTheAccessToken() throws Exception {
        Staff admin = locationAdmin(lnx);
        MvcResult login = google("ok:" + admin.getEmail().toUpperCase())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.staff.username").value(admin.getUsername()))
                .andExpect(cookie().httpOnly(COOKIE, true))
                .andExpect(cookie().sameSite(COOKIE, "Strict"))
                .andExpect(cookie().path(COOKIE, "/api/v1/auth"))
                .andReturn();

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(admin.getId().toString()));

        assertThat(staffRepository.findById(admin.getId()).orElseThrow().getLastLoginAt()).isNotNull();
        Integer audit = jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE action = 'AUTH_LOGIN'", Integer.class);
        assertThat(audit).isEqualTo(1);
    }

    @Test
    void refreshTokenIsStoredHashedNotInPlainText() throws Exception {
        Staff admin = locationAdmin(lnx);
        String raw = refreshCookie(google("ok:" + admin.getEmail()).andReturn());
        Integer plain = jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE token_hash = ?", Integer.class, raw);
        assertThat(plain).isZero();
        Integer hashed = jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE token_hash = ?", Integer.class,
                AuthService.hash(raw));
        assertThat(hashed).isEqualTo(1);
    }

    @Test
    void unknownGoogleAccountIsRejected() throws Exception {
        google("ok:stranger@example.com").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void unverifiedGoogleEmailIsRejected() throws Exception {
        Staff admin = locationAdmin(lnx);
        google("unverified:" + admin.getEmail()).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidGoogleTokenIsRejected() throws Exception {
        google("garbage").andExpect(status().isUnauthorized());
    }

    @Test
    void staffWithoutLoginAccessCannotSignIn() throws Exception {
        Staff noLogin = newStaff(Set.of(com.neelkanthgym.crm.security.Role.TRAINER), idsOf(lnx), false);
        google("ok:" + noLogin.getEmail()).andExpect(status().isUnauthorized());

        Staff inactive = locationAdmin(lnx);
        inactive.setActive(false);
        staffRepository.saveAndFlush(inactive);
        google("ok:" + inactive.getEmail()).andExpect(status().isUnauthorized());
    }

    @Test
    void badOriginIsRefused() throws Exception {
        Staff admin = locationAdmin(lnx);
        mvc.perform(post("/api/v1/auth/google").header(HttpHeaders.ORIGIN, "https://evil.example")
                        .contentType(MediaType.APPLICATION_JSON).content(body(map("idToken", "ok:" + admin.getEmail()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void refreshRotatesTheTokenAndOldOneIsDead() throws Exception {
        Staff admin = locationAdmin(lnx);
        String first = refreshCookie(google("ok:" + admin.getEmail()).andReturn());

        MvcResult second = refresh(first).andExpect(status().isOk()).andReturn();
        String secondToken = refreshCookie(second);
        assertThat(secondToken).isNotEqualTo(first);

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(second)))
                .andExpect(status().isOk());

        // replaying the old token is treated as theft: it fails AND kills the new token too
        refresh(first).andExpect(status().isUnauthorized());
        refresh(secondToken).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutCookieOrWithJunkIsUnauthorized() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
        refresh("not-a-real-token").andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        Staff admin = locationAdmin(lnx);
        String token = refreshCookie(google("ok:" + admin.getEmail()).andReturn());
        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie(COOKIE, token)))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(COOKIE, 0));
        refresh(token).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void deactivatingStaffEndsTheirRefreshSessions() throws Exception {
        Staff sa = superAdmin();
        Staff admin = locationAdmin(lnx);
        String token = refreshCookie(google("ok:" + admin.getEmail()).andReturn());

        mvc.perform(put("/api/v1/staff/" + admin.getId() + "/access").header(HttpHeaders.AUTHORIZATION, bearer(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(map("roles", List.of("LOCATION_ADMIN"), "locationIds", List.of(lnx.getId()),
                                "loginEnabled", false, "active", true))))
                .andExpect(status().isOk());

        refresh(token).andExpect(status().isUnauthorized());
        Integer live = jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE revoked_at IS NULL", Integer.class);
        assertThat(live).isZero();
    }

    @Test
    void expiredOrTamperedAccessTokenIsRejected() throws Exception {
        Staff admin = locationAdmin(lnx);
        String token = jwtService.issueAccessToken(admin.getId());
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token + "x"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }
}
