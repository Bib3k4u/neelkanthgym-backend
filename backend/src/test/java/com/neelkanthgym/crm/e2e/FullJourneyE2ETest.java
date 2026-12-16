package com.neelkanthgym.crm.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import com.neelkanthgym.crm.auth.BootstrapSuperAdminRunner;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/**
 * A realistic day-one story over REAL HTTP (real server port, real cookies, real database):
 * the owner is bootstrapped, builds the team, each person signs in and sees only what they should.
 * Only Google's token check is faked ("ok:<email>").
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "app.bootstrap.superadmin-email=owner@gym.test",
    "app.bootstrap.superadmin-phone=98100 11111",
    "app.bootstrap.superadmin-username=owner"
})
class FullJourneyE2ETest extends IntegrationTest {

    @LocalServerPort
    int port;
    @Autowired
    BootstrapSuperAdminRunner bootstrap;

    /** One signed-in (or anonymous) browser: own cookie jar, remembers its access token. */
    final class Browser {
        final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
        String token;

        Res send(String method, String path, Object body, Map<String, String> headers) throws Exception {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(jsonMapper.writeValueAsString(body)));
            if (body != null) {
                b.header("Content-Type", "application/json");
            }
            if (token != null) {
                b.header("Authorization", "Bearer " + token);
            }
            headers.forEach(b::header);
            HttpResponse<String> r = http.send(b.build(), BodyHandlers.ofString());
            return new Res(r);
        }

        Res get(String path) throws Exception { return send("GET", path, null, Map.of()); }
        Res post(String path, Object body) throws Exception { return send("POST", path, body, Map.of()); }
        Res put(String path, Object body) throws Exception { return send("PUT", path, body, Map.of()); }
        Res delete(String path) throws Exception { return send("DELETE", path, null, Map.of()); }

        Browser signIn(String email) throws Exception {
            Res r = post("/api/v1/auth/google", map("idToken", "ok:" + email));
            assertThat(r.status).as("sign in " + email + ": " + r.body).isEqualTo(200);
            token = r.json().get("accessToken").asString();
            return this;
        }
    }

    final class Res {
        final int status;
        final String body;
        final HttpResponse<String> raw;

        Res(HttpResponse<String> raw) { this.raw = raw; this.status = raw.statusCode(); this.body = raw.body(); }

        JsonNode json() { return jsonMapper.readTree(body); }
        String header(String name) { return raw.headers().firstValue(name).orElse(null); }
        Res expect(int expected) {
            assertThat(status).as("expected HTTP %d but got %d, body: %s", expected, status, body).isEqualTo(expected);
            return this;
        }
    }

    private Map<String, Object> newStaff(String username, String phone, String email, String role, String locationId,
            boolean login) {
        Map<String, Object> m = map("username", username, "phone", phone, "roles", List.of(role),
                "locationIds", List.of(locationId), "loginEnabled", login);
        if (email != null) {
            m.put("email", email);
        }
        return m;
    }

    @Test
    void ownerBuildsTheTeamAndEveryoneSeesOnlyWhatTheyShould() throws Exception {
        bootstrap.run(null); // first start: creates the owner

        // ---- anonymous visitor
        Browser anon = new Browser();
        anon.get("/api/v1/locations").expect(401);
        Res health = anon.get("/actuator/health").expect(200);
        assertThat(health.json().get("status").asString()).isEqualTo("UP");
        assertThat(health.header("X-Request-Id")).isNotBlank();
        assertThat(health.header("X-Frame-Options")).isEqualTo("DENY");
        assertThat(health.header("X-Content-Type-Options")).isEqualTo("nosniff");

        // ---- strangers cannot get in
        anon.post("/api/v1/auth/google", map("idToken", "ok:stranger@gym.test")).expect(401);
        anon.post("/api/v1/auth/google", map("idToken", "not-a-token")).expect(401);
        anon.post("/api/v1/auth/google", map("idToken", "unverified:owner@gym.test")).expect(401);

        // ---- the owner signs in
        Browser owner = new Browser();
        Res ownerLogin = owner.post("/api/v1/auth/google", map("idToken", "ok:Owner@Gym.test")).expect(200);
        owner.token = ownerLogin.json().get("accessToken").asString();
        String setCookie = ownerLogin.header("Set-Cookie");
        assertThat(setCookie).contains("crm_refresh=").contains("HttpOnly").contains("SameSite=Strict")
                .contains("Path=/api/v1/auth");
        assertThat(ownerLogin.body).doesNotContain("crm_refresh"); // refresh token never in the JSON body

        Res me = owner.get("/api/v1/me").expect(200);
        assertThat(me.json().get("username").asString()).isEqualTo("owner");
        assertThat(me.json().get("phone").asString()).isEqualTo("+919810011111");
        assertThat(me.json().get("roles").get(0).asString()).isEqualTo("SUPER_ADMIN");
        assertThat(me.json().get("effectivePermissions").size()).isGreaterThan(20);

        // ---- the two seeded branches, then a third
        assertThat(owner.get("/api/v1/locations").expect(200).json().size()).isEqualTo(2);
        Res preet = owner.post("/api/v1/locations", map("name", "Preet Vihar", "code", "pvh",
                "addressLine", "Test Road", "phone", "9810055555")).expect(201);
        assertThat(preet.json().get("code").asString()).isEqualTo("PVH");
        assertThat(owner.get("/api/v1/locations").expect(200).json().size()).isEqualTo(3);

        // ---- the owner builds the team
        String lnxId = lnx.getId().toString();
        String mdvId = mdv.getId().toString();
        Res amit = owner.post("/api/v1/staff", newStaff("Amit.Admin", "98100 22222", "amit@gym.test", "LOCATION_ADMIN", lnxId, true)).expect(201);
        Res sam = owner.post("/api/v1/staff", newStaff("sam", "9810033333", "sam@gym.test", "TRAINER", lnxId, true)).expect(201);
        Res neha = owner.post("/api/v1/staff", newStaff("neha", "9810044444", null, "TRAINER", mdvId, false)).expect(201);
        String amitId = amit.json().get("id").asString();
        String samId = sam.json().get("id").asString();
        String nehaId = neha.json().get("id").asString();
        assertThat(amit.json().get("username").asString()).isEqualTo("amit.admin");

        // duplicates and rule violations
        owner.post("/api/v1/staff", newStaff("sam", "9810099999", "x@gym.test", "TRAINER", lnxId, true)).expect(409);
        owner.post("/api/v1/staff", newStaff("sam2", "+91 98100 33333", "y@gym.test", "TRAINER", lnxId, true)).expect(409);
        owner.post("/api/v1/staff", newStaff("sam3", "9810088888", "SAM@gym.test", "TRAINER", lnxId, true)).expect(409);
        owner.post("/api/v1/staff", newStaff("nologin", "9810077777", null, "TRAINER", lnxId, true)).expect(422);
        owner.post("/api/v1/staff", map("username", "nolocation", "phone", "9810066666", "roles", List.of("TRAINER"),
                "locationIds", List.of(), "loginEnabled", false)).expect(422);

        // ---- Neha has no login access
        anon.post("/api/v1/auth/google", map("idToken", "ok:neha@gym.test")).expect(401);

        // ---- Amit (Location Admin at Laxmi Nagar)
        Browser amitB = new Browser().signIn("amit@gym.test");
        JsonNode amitLocations = amitB.get("/api/v1/locations").expect(200).json();
        assertThat(amitLocations.size()).isEqualTo(1);
        assertThat(amitLocations.get(0).get("code").asString()).isEqualTo("LNX");
        amitB.get("/api/v1/locations/" + mdvId).expect(403);
        amitB.post("/api/v1/locations", map("name", "X", "code", "XX", "addressLine", "a")).expect(403);
        amitB.post("/api/v1/staff", newStaff("evil", "9810011100", "evil@gym.test", "SUPER_ADMIN", lnxId, true)).expect(403);
        amitB.put("/api/v1/staff/" + amitId + "/access", map("roles", List.of("SUPER_ADMIN"), "loginEnabled", true, "active", true)).expect(403);
        JsonNode amitSees = amitB.get("/api/v1/staff").expect(200).json().get("content");
        assertThat(amitSees.toString()).contains(samId).doesNotContain(nehaId);
        amitB.get("/api/v1/staff/" + nehaId).expect(404); // other branch: not even visible
        assertThat(amitB.get("/api/v1/me").expect(200).json().get("effectivePermissions").toString())
                .contains("MEMBERSHIP_SELL").contains("DISCOUNT_APPLY").doesNotContain("PAYMENT_VOID").doesNotContain("STAFF_MANAGE");

        // ---- Sam (Trainer)
        Browser samB = new Browser().signIn("sam@gym.test");
        assertThat(samB.get("/api/v1/me").expect(200).json().get("effectivePermissions").toString())
                .isEqualTo("[\"MEMBER_VIEW_ASSIGNED\"]");
        samB.get("/api/v1/staff").expect(403);
        samB.get("/api/v1/staff/" + amitId).expect(403);
        samB.get("/api/v1/staff/" + samId).expect(200);
        Res samEdit = samB.put("/api/v1/me/profile", map("fullName", "Sam Singh", "bio", "Head coach")).expect(200);
        assertThat(samEdit.json().get("fullName").asString()).isEqualTo("Sam Singh");

        // ---- the owner changes Amit's access: effective at once, no re-login needed
        owner.put("/api/v1/staff/" + amitId + "/access", map("roles", List.of("LOCATION_ADMIN"), "locationIds", List.of(lnxId),
                "loginEnabled", true, "active", true, "permissionOverrides", Map.of("PAYMENT_VOID", true, "DISCOUNT_APPLY", false))).expect(200);
        assertThat(amitB.get("/api/v1/me").expect(200).json().get("effectivePermissions").toString())
                .contains("PAYMENT_VOID").doesNotContain("DISCOUNT_APPLY");

        // ---- the owner edits profiles
        owner.put("/api/v1/staff/" + samId + "/profile", map("username", "sam", "phone", "9810033333", "email", "sam@gym.test",
                "fullName", "Sam Singh", "photoUrl", "https://res.cloudinary.com/demo/sam.webp")).expect(200);
        owner.put("/api/v1/staff/" + samId + "/profile", map("username", "sam", "phone", "9810022222", "email", "sam@gym.test")).expect(409); // Amit's phone
        owner.put("/api/v1/staff/" + samId + "/profile", map("username", "sam", "phone", "9810033333", "photoUrl", "http://insecure")).expect(400);

        // ---- refresh rotation, theft detection
        String firstRefresh = refreshValue(amitB);
        Res rotated = amitB.post("/api/v1/auth/refresh", null).expect(200);
        amitB.token = rotated.json().get("accessToken").asString();
        amitB.get("/api/v1/me").expect(200);
        String secondRefresh = refreshValue(amitB);
        assertThat(secondRefresh).isNotEqualTo(firstRefresh);
        // an attacker replays the first token from another machine
        Browser attacker = new Browser();
        attacker.send("POST", "/api/v1/auth/refresh", null, Map.of("Cookie", "crm_refresh=" + firstRefresh)).expect(401);
        // ...which also kills the real user's current session
        amitB.post("/api/v1/auth/refresh", null).expect(401);

        // ---- the owner deactivates Sam: his token and refresh die immediately
        owner.put("/api/v1/staff/" + samId + "/access", map("roles", List.of("TRAINER"), "locationIds", List.of(lnxId),
                "loginEnabled", true, "active", false)).expect(200);
        samB.get("/api/v1/me").expect(401);
        samB.post("/api/v1/auth/refresh", null).expect(401);
        anon.post("/api/v1/auth/google", map("idToken", "ok:sam@gym.test")).expect(401);
        // ...and can be switched back on
        owner.put("/api/v1/staff/" + samId + "/access", map("roles", List.of("TRAINER"), "locationIds", List.of(lnxId),
                "loginEnabled", true, "active", true)).expect(200);
        new Browser().signIn("sam@gym.test").get("/api/v1/me").expect(200);

        // ---- delete Neha (soft) and reuse her phone
        owner.delete("/api/v1/staff/" + nehaId).expect(204);
        owner.get("/api/v1/staff/" + nehaId).expect(404);
        owner.post("/api/v1/staff", newStaff("neha2", "9810044444", null, "TRAINER", mdvId, false)).expect(201);

        // ---- guards on the owner
        String ownerId = me.json().get("id").asString();
        owner.delete("/api/v1/staff/" + ownerId).expect(422);
        owner.put("/api/v1/staff/" + ownerId + "/access", map("roles", List.of("TRAINER"), "locationIds", List.of(lnxId),
                "loginEnabled", true, "active", true)).expect(422);

        // ---- logout
        Browser amit2 = new Browser().signIn("amit@gym.test");
        amit2.post("/api/v1/auth/logout", null).expect(204);
        amit2.post("/api/v1/auth/refresh", null).expect(401);

        // ---- CORS: the admin site may call us, other sites may not
        Res allowed = anon.send("OPTIONS", "/api/v1/staff", null, Map.of("Origin", "http://localhost:3000",
                "Access-Control-Request-Method", "GET", "Access-Control-Request-Headers", "authorization"));
        assertThat(allowed.header("Access-Control-Allow-Origin")).isEqualTo("http://localhost:3000");
        assertThat(allowed.header("Access-Control-Allow-Credentials")).isEqualTo("true");
        Res denied = anon.send("OPTIONS", "/api/v1/staff", null, Map.of("Origin", "https://evil.example",
                "Access-Control-Request-Method", "GET"));
        assertThat(denied.header("Access-Control-Allow-Origin")).isNull();
        anon.send("POST", "/api/v1/auth/google", map("idToken", "ok:owner@gym.test"), Map.of("Origin", "https://evil.example")).expect(403);

        // ---- the audit trail recorded the story
        List<String> actions = jdbc.queryForList("SELECT DISTINCT action FROM audit_log", String.class);
        assertThat(actions).contains("STAFF_BOOTSTRAPPED", "AUTH_LOGIN", "LOCATION_CREATED", "STAFF_CREATED",
                "STAFF_ACCESS_UPDATED", "STAFF_UPDATED", "STAFF_SELF_UPDATED", "STAFF_DELETED");
        Integer byOwner = jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE action = 'STAFF_CREATED' AND actor_id = ?::uuid", Integer.class, ownerId);
        assertThat(byOwner).isGreaterThanOrEqualTo(4);

        // ---- nothing sensitive in the database in plain text
        Integer plainTokens = jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE length(token_hash) <> 64", Integer.class);
        assertThat(plainTokens).isZero();
    }

    private static String refreshValue(Browser b) {
        return b.cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("crm_refresh")).findFirst().orElseThrow().getValue();
    }
}
