package com.neelkanthgym.crm.support;

import com.neelkanthgym.crm.config.CacheConfig;
import com.neelkanthgym.crm.location.Location;
import com.neelkanthgym.crm.location.LocationRepository;
import com.neelkanthgym.crm.security.JwtService;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.Role;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.staff.StaffRepository;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Base for API tests: real Spring context + real PostgreSQL, clean staff data before each test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({FakeGoogleVerifierConfig.class, FakeCloudinaryConfig.class})
public abstract class IntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected StaffRepository staffRepository;
    @Autowired
    protected LocationRepository locationRepository;
    @Autowired
    protected JwtService jwtService;
    @Autowired
    protected CacheManager cacheManager;
    @Autowired
    protected JsonMapper jsonMapper;

    protected Location lnx;
    protected Location mdv;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE payment, membership_extension, membership, receipt_counter, person_note, person_transfer, person_trial, person CASCADE");
        jdbc.execute("TRUNCATE import_batch CASCADE");
        jdbc.execute("TRUNCATE gallery_image, notice");
        FakeCloudinaryConfig.DESTROYED.clear();
        jdbc.execute("TRUNCATE refresh_token, staff_permission_override, staff_location, staff_role, staff, audit_log CASCADE");
        // pricing data: keep the four seeded plan types, drop everything else
        jdbc.execute("TRUNCATE plan_price, plan_location, location_fee");
        jdbc.update("DELETE FROM plan WHERE name NOT IN ('Monthly', 'Quarterly', 'Half-yearly', 'Yearly')");
        jdbc.update("UPDATE plan SET active = true");
        jdbc.update("DELETE FROM location WHERE code NOT IN ('LNX', 'MDV')");
        jdbc.update("UPDATE location SET active = true");
        cacheManager.getCache(CacheConfig.STAFF_PRINCIPALS).clear();
        lnx = locationRepository.findAll().stream().filter(l -> l.getCode().equals("LNX")).findFirst().orElseThrow();
        mdv = locationRepository.findAll().stream().filter(l -> l.getCode().equals("MDV")).findFirst().orElseThrow();
    }

    protected Staff newStaff(Set<Role> roles, Set<UUID> locationIds, boolean loginEnabled) {
        int n = SEQ.incrementAndGet();
        Staff s = new Staff();
        s.setUsername("user" + n);
        s.setPhone("+9198765" + (10000 + n));
        s.setEmail("user" + n + "@example.com");
        s.setLoginEnabled(loginEnabled);
        s.getRoles().addAll(roles);
        s.getLocationIds().addAll(locationIds);
        return staffRepository.saveAndFlush(s);
    }

    protected Staff superAdmin() {
        return newStaff(Set.of(Role.SUPER_ADMIN), Set.of(), true);
    }

    protected Staff locationAdmin(Location... locations) {
        return newStaff(Set.of(Role.LOCATION_ADMIN), idsOf(locations), true);
    }

    protected Staff trainer(Location... locations) {
        return newStaff(Set.of(Role.TRAINER), idsOf(locations), true);
    }

    protected String bearer(Staff staff) {
        return "Bearer " + jwtService.issueAccessToken(staff.getId());
    }

    protected void override(Staff staff, Permission permission, boolean granted) {
        staff.getPermissionOverrides().put(permission, granted);
        staffRepository.saveAndFlush(staff);
        cacheManager.getCache(CacheConfig.STAFF_PRINCIPALS).evict(staff.getId());
    }

    protected String body(Object value) {
        return jsonMapper.writeValueAsString(value);
    }

    protected static Set<UUID> idsOf(Location... locations) {
        Set<UUID> ids = new java.util.HashSet<>();
        for (Location l : locations) {
            ids.add(l.getId());
        }
        return ids;
    }

    protected static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }
}
