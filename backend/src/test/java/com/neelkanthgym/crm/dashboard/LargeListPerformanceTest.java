package com.neelkanthgym.crm.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** The scale target: ~1,000 members per branch (tested with 2,500) must stay quick for lists, search and the dashboard. */
class LargeListPerformanceTest extends IntegrationTest {

    private static final long LIMIT_MS = 1500;

    private long timed(Staff who, String url, int expectedStatus) throws Exception {
        long start = System.nanoTime();
        mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(who))).andExpect(status().is(expectedStatus));
        return (System.nanoTime() - start) / 1_000_000;
    }

    @Test
    void listsSearchAndDashboardStayFastWithThousandsOfMembers() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        for (var loc : new com.neelkanthgym.crm.location.Location[] {lnx, mdv}) {
            jdbc.update("""
                    INSERT INTO person (id, full_name, phone, location_id, stage, paid_until, joined_on, follow_up_status,
                                        created_at, updated_at, version)
                    SELECT gen_random_uuid(), 'Member ' || g, '+91' || (7000000000 + g + ?), ?, 'MEMBER',
                           ?::date + ((g % 120) - 40), ?::date - (g % 400), 'JOINED', now() - (g || ' minutes')::interval, now(), 0
                    FROM generate_series(1, 2500) g
                    """, loc == lnx ? 0 : 100000, loc.getId(), today, today);
        }
        jdbc.execute("ANALYZE person");
        Staff owner = superAdmin();
        String l = lnx.getId().toString();

        String[] urls = {
                "/api/v1/people?size=20",
                "/api/v1/people?locationId=" + l + "&size=20&page=60",
                "/api/v1/people?q=member 1999",
                "/api/v1/people?q=7000001234",
                "/api/v1/people?locationId=" + l + "&standing=EXPIRED&sort=EXPIRY",
                "/api/v1/people?locationId=" + l + "&expiryFrom=" + today + "&expiryTo=" + today.plusDays(7) + "&sort=EXPIRY",
                "/api/v1/people?stage=MEMBER&sort=NAME&size=50",
                "/api/v1/dashboard"};
        timed(owner, urls[0], 200); // warm up
        for (String url : urls) {
            long ms = timed(owner, url, 200);
            System.out.println("PERF " + ms + " ms  " + url);
            assertThat(ms).as(url).isLessThan(LIMIT_MS);
        }
        mvc.perform(get("/api/v1/people?locationId=" + l).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.totalElements").value(2500));
    }
}
