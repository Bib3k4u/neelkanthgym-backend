package com.neelkanthgym.crm.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.location.Location;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class DashboardApiTest extends IntegrationTest {

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata"));
    }

    private ResultActions dash(Staff who, String query) throws Exception {
        return mvc.perform(get("/api/v1/dashboard" + query).header(HttpHeaders.AUTHORIZATION, bearer(who)));
    }

    private int seq = 0;

    private void member(Location loc, String name, LocalDate paidUntil, String stage) {
        seq++;
        jdbc.update("""
                INSERT INTO person (id, full_name, phone, location_id, stage, paid_until, joined_on, follow_up_status, follow_up_date,
                                    created_at, updated_at, version)
                VALUES (gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?, ?, now(), now(), 0)
                """, name, "+9190000" + String.format("%05d", seq), loc.getId(), stage, paidUntil,
                "MEMBER".equals(stage) ? today().minusDays(10) : null,
                "MEMBER".equals(stage) ? "JOINED" : "NEW", "LEAD".equals(stage) ? today() : null);
    }

    @Test
    void countsEveryBucketAndSplitsByLocation() throws Exception {
        LocalDate t = today();
        member(lnx, "Active", t.plusDays(40), "MEMBER");
        member(lnx, "Expiring today", t, "MEMBER");
        member(lnx, "Expiring in 7", t.plusDays(7), "MEMBER");
        member(lnx, "Expiring in 8", t.plusDays(8), "MEMBER");
        member(lnx, "Expired yesterday", t.minusDays(1), "MEMBER");
        member(lnx, "Expired 30 days", t.minusDays(30), "MEMBER");
        member(lnx, "Expired 31 days", t.minusDays(31), "MEMBER");
        member(lnx, "No plan", null, "MEMBER");
        member(lnx, "A lead", null, "LEAD");
        member(lnx, "A trial", null, "TRIAL");
        member(mdv, "Other branch active", t.plusDays(3), "MEMBER");

        Staff owner = superAdmin();
        dash(owner, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.people.activeMembers").value(5))
                .andExpect(jsonPath("$.people.expiringSoon").value(3))
                .andExpect(jsonPath("$.people.expiredRecently").value(2))
                .andExpect(jsonPath("$.people.expiredTotal").value(3))
                .andExpect(jsonPath("$.people.membersWithoutPlan").value(1))
                .andExpect(jsonPath("$.people.leads").value(1))
                .andExpect(jsonPath("$.people.trials").value(1))
                .andExpect(jsonPath("$.people.followUpsDue").value(1))
                .andExpect(jsonPath("$.locations.length()").value(2))
                .andExpect(jsonPath("$.collections.todayPaise").value(0));
        dash(owner, "?locationId=" + mdv.getId()).andExpect(jsonPath("$.people.activeMembers").value(1))
                .andExpect(jsonPath("$.locations.length()").value(1));
        dash(owner, "?expiringDays=10").andExpect(jsonPath("$.people.expiringSoon").value(4));
    }

    @Test
    void locationAdminSeesOnlyTheirBranchAndTrainersAreRefused() throws Exception {
        member(lnx, "Mine", today().plusDays(20), "MEMBER");
        member(mdv, "Theirs", today().plusDays(20), "MEMBER");
        Staff admin = locationAdmin(lnx);
        dash(admin, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.people.activeMembers").value(1))
                .andExpect(jsonPath("$.locations.length()").value(1))
                .andExpect(jsonPath("$.locations[0].code").value("LNX"));
        dash(admin, "?locationId=" + mdv.getId()).andExpect(status().isForbidden());
        dash(trainer(lnx), "").andExpect(status().isForbidden());
    }

    @Test
    void moneyIsHiddenFromPeopleWhoCannotSeePayments() throws Exception {
        Staff admin = locationAdmin(lnx);
        override(admin, Permission.PAYMENT_VIEW, false);
        dash(admin, "").andExpect(status().isOk()).andExpect(jsonPath("$.collections").doesNotExist())
                .andExpect(jsonPath("$.locations[0].todayPaise").doesNotExist());
    }

    @Test
    void takingsCanBeFilteredByPaymentMode() throws Exception {
        UUID personId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO person (id, full_name, phone, location_id, stage, created_at, updated_at, version)
                VALUES (?, 'Payer', '+919000012345', ?, 'MEMBER', now(), now(), 0)
                """, personId, lnx.getId());
        jdbc.update("""
                INSERT INTO payment (id, receipt_no, location_id, person_id, type, amount_paise, mode, paid_at, created_at, updated_at, version)
                VALUES (gen_random_uuid(), 'LNX/T/1', ?, ?, 'MEMBERSHIP', 120000, 'CASH', now(), now(), now(), 0),
                       (gen_random_uuid(), 'LNX/T/2', ?, ?, 'MEMBERSHIP', 80000, 'UPI', now(), now(), now(), 0)
                """, lnx.getId(), personId, lnx.getId(), personId);
        Staff owner = superAdmin();
        dash(owner, "").andExpect(jsonPath("$.collections.todayPaise").value(200000))
                .andExpect(jsonPath("$.collections.todayCount").value(2))
                .andExpect(jsonPath("$.collections.monthPaise").value(org.hamcrest.Matchers.greaterThanOrEqualTo(200000)))
                .andExpect(jsonPath("$.collections.todayByMode.CASH").value(120000))
                .andExpect(jsonPath("$.collections.todayByMode.UPI").value(80000))
                .andExpect(jsonPath("$.locations[?(@.code=='LNX')].todayPaise").value(200000));
        // Filtering by mode narrows the totals but the by-mode strip keeps showing every mode.
        dash(owner, "?mode=CASH").andExpect(jsonPath("$.collections.todayPaise").value(120000))
                .andExpect(jsonPath("$.collections.todayCount").value(1))
                .andExpect(jsonPath("$.collections.todayByMode.UPI").value(80000))
                .andExpect(jsonPath("$.locations[?(@.code=='LNX')].todayPaise").value(120000));
        dash(owner, "?mode=UPI").andExpect(jsonPath("$.collections.todayPaise").value(80000));
        dash(owner, "?mode=CARD").andExpect(jsonPath("$.collections.todayPaise").value(0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment", Integer.class)).isEqualTo(2);
    }
}
