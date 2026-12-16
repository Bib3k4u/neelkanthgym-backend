package com.neelkanthgym.crm.membership;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.location.Location;
import com.neelkanthgym.crm.plan.Plan;
import com.neelkanthgym.crm.plan.PlanRepository;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

class SalesApiTest extends IntegrationTest {

    @Autowired
    PlanRepository planRepository;

    Plan monthly;
    Plan quarterly;
    Staff owner;
    Staff admin;

    static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata"));
    }

    static String fy() {
        LocalDate d = today();
        int start = d.getMonthValue() >= 4 ? d.getYear() : d.getYear() - 1;
        return "%d-%02d".formatted(start, (start + 1) % 100);
    }

    @BeforeEach
    void setUp() throws Exception {
        monthly = planRepository.findAll().stream().filter(p -> p.getName().equals("Monthly")).findFirst().orElseThrow();
        quarterly = planRepository.findAll().stream().filter(p -> p.getName().equals("Quarterly")).findFirst().orElseThrow();
        owner = superAdmin();
        admin = locationAdmin(lnx);
        call(put("/api/v1/plans/" + monthly.getId() + "/locations/" + lnx.getId()), owner, map("available", true, "amountPaise", 150000)).andExpect(status().isOk());
        call(put("/api/v1/plans/" + quarterly.getId() + "/locations/" + lnx.getId()), owner, map("available", true, "amountPaise", 400000)).andExpect(status().isOk());
        call(put("/api/v1/locations/" + lnx.getId() + "/fees"), owner, map("joiningFeePaise", 50000, "dayPassFeePaise", 20000)).andExpect(status().isOk());
    }

    ResultActions call(MockHttpServletRequestBuilder req, Staff who, Object payload) throws Exception {
        req.header(HttpHeaders.AUTHORIZATION, bearer(who));
        if (payload != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body(payload));
        }
        return mvc.perform(req);
    }

    JsonNode json(ResultActions r) throws Exception {
        return jsonMapper.readTree(r.andReturn().getResponse().getContentAsString());
    }

    int phoneSeq = 1000;

    String person(Staff who, Location where, String name) throws Exception {
        String phone = "98" + (10000000 + phoneSeq++);
        return json(call(post("/api/v1/people"), who, map("fullName", name, "phone", phone, "locationId", where.getId().toString()))
                .andExpect(status().isCreated())).get("id").asString();
    }

    Map<String, Object> sale(Plan plan, String mode) {
        return map("planId", plan.getId().toString(), "paymentMode", mode);
    }

    JsonNode sell(Staff who, String personId, Map<String, Object> payload) throws Exception {
        return json(call(post("/api/v1/people/" + personId + "/memberships"), who, payload).andExpect(status().isCreated()));
    }

    // -------------------------------------------------------------- first sale

    @Test
    void firstSaleAddsJoiningFeeMakesThemAMemberAndIssuesAReceipt() throws Exception {
        String id = person(admin, lnx, "New Joiner");
        LocalDate today = today();
        JsonNode result = sell(admin, id, sale(monthly, "CASH"));

        assertThat(result.get("totalPaise").asLong()).isEqualTo(200000); // 1,500 + 500 joining fee
        assertThat(result.get("receiptNo").asString()).isEqualTo("LNX/" + fy() + "/000001");
        JsonNode m = result.get("membership");
        assertThat(m.get("startDate").asString()).isEqualTo(today.toString());
        assertThat(m.get("endDate").asString()).isEqualTo(today.plusMonths(1).minusDays(1).toString());
        assertThat(m.get("phase").asString()).isEqualTo("ACTIVE");
        assertThat(m.get("joiningFeePaise").asLong()).isEqualTo(50000);

        call(get("/api/v1/people/" + id), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("MEMBER"))
                .andExpect(jsonPath("$.standing").value("ACTIVE"))
                .andExpect(jsonPath("$.planName").value("Monthly"))
                .andExpect(jsonPath("$.paidUntil").value(today.plusMonths(1).minusDays(1).toString()))
                .andExpect(jsonPath("$.joinedOn").value(today.toString()));

        // the payment records who collected it, automatically
        call(get("/api/v1/payments?personId=" + id), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].amountPaise").value(200000))
                .andExpect(jsonPath("$.content[0].collectedById").value(admin.getId().toString()))
                .andExpect(jsonPath("$.content[0].mode").value("CASH"))
                .andExpect(jsonPath("$.content[0].status").value("PAID"))
                .andExpect(jsonPath("$.totals.netPaise").value(200000))
                .andExpect(jsonPath("$.totals.byMode.CASH").value(200000));
    }

    @Test
    void quotePreviewShowsTheRealNumbersBeforeSaving() throws Exception {
        String id = person(admin, lnx, "Quote Me");
        call(get("/api/v1/people/" + id + "/sale-quote?planId=" + quarterly.getId()), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listPricePaise").value(400000))
                .andExpect(jsonPath("$.joiningFeePaise").value(50000))
                .andExpect(jsonPath("$.firstMembership").value(true))
                .andExpect(jsonPath("$.maxDiscountPaise").value(20000))
                .andExpect(jsonPath("$.endDate").value(today().plusMonths(3).minusDays(1).toString()));
        // a quote does not sell anything
        call(get("/api/v1/people/" + id + "/memberships"), admin, null).andExpect(jsonPath("$.length()").value(0));
    }

    // ------------------------------------------------------------------ renewal

    @Test
    void renewalWhileActiveQueuesAfterTheCurrentOneWithNoJoiningFee() throws Exception {
        String id = person(admin, lnx, "Renewer");
        sell(admin, id, sale(monthly, "UPI"));
        JsonNode second = sell(admin, id, sale(monthly, "CASH"));
        LocalDate firstEnd = today().plusMonths(1).minusDays(1);
        assertThat(second.get("totalPaise").asLong()).isEqualTo(150000);
        assertThat(second.get("membership").get("startDate").asString()).isEqualTo(firstEnd.plusDays(1).toString());
        assertThat(second.get("membership").get("phase").asString()).isEqualTo("UPCOMING");
        assertThat(second.get("receiptNo").asString()).isEqualTo("LNX/" + fy() + "/000002");
        call(get("/api/v1/people/" + id), admin, null)
                .andExpect(jsonPath("$.paidUntil").value(firstEnd.plusDays(1).plusMonths(1).minusDays(1).toString()));
    }

    @Test
    void cannotStartBeforeTheCurrentMembershipEnds() throws Exception {
        String id = person(admin, lnx, "Overlap");
        sell(admin, id, sale(monthly, "CASH"));
        Map<String, Object> overlapping = sale(monthly, "CASH");
        overlapping.put("startDate", today().plusDays(5).toString());
        call(post("/api/v1/people/" + id + "/memberships"), admin, overlapping).andExpect(status().isUnprocessableContent());
    }

    @Test
    void backdatedFirstSaleAndRenewalAfterExpiryStartsToday() throws Exception {
        String id = person(admin, lnx, "Joined Earlier");
        Map<String, Object> past = sale(monthly, "CASH");
        past.put("startDate", today().minusMonths(3).toString());
        JsonNode first = sell(admin, id, past);
        assertThat(first.get("membership").get("phase").asString()).isEqualTo("EXPIRED");
        call(get("/api/v1/people/" + id), admin, null).andExpect(jsonPath("$.standing").value("EXPIRED"));
        JsonNode renewal = sell(admin, id, sale(monthly, "CASH"));
        assertThat(renewal.get("membership").get("startDate").asString()).isEqualTo(today().toString());
        call(get("/api/v1/people/" + id), admin, null).andExpect(jsonPath("$.standing").value("ACTIVE"));
        Map<String, Object> tooOld = sale(monthly, "CASH");
        tooOld.put("startDate", today().minusYears(3).toString());
        call(post("/api/v1/people/" + id + "/memberships"), admin, tooOld).andExpect(status().isUnprocessableContent());
    }

    // ----------------------------------------------------------------- pricing

    @Test
    void planMustBeOfferedAtThePersonsLocation() throws Exception {
        String id = person(owner, mdv, "Other Branch");
        call(post("/api/v1/people/" + id + "/memberships"), owner, sale(monthly, "CASH")).andExpect(status().isUnprocessableContent());
    }

    @Test
    void staleTotalIsRefused() throws Exception {
        String id = person(admin, lnx, "Stale Price");
        Map<String, Object> req = sale(monthly, "CASH");
        req.put("expectedTotalPaise", 123);
        call(post("/api/v1/people/" + id + "/memberships"), admin, req).andExpect(status().isConflict());
        req.put("expectedTotalPaise", 200000);
        call(post("/api/v1/people/" + id + "/memberships"), admin, req).andExpect(status().isCreated());
    }

    // --------------------------------------------------------------- discounts

    @Test
    void locationAdminDiscountIsCappedAtFivePercentAndNeedsAReason() throws Exception {
        String id = person(admin, lnx, "Discounted");
        Map<String, Object> noReason = sale(monthly, "CASH");
        noReason.put("discountPaise", 5000);
        call(post("/api/v1/people/" + id + "/memberships"), admin, noReason).andExpect(status().isUnprocessableContent());

        Map<String, Object> tooMuch = sale(monthly, "CASH");
        tooMuch.put("discountPaise", 7600); // 5% of 1,500 is 75
        tooMuch.put("discountReason", "Friend of owner");
        call(post("/api/v1/people/" + id + "/memberships"), admin, tooMuch).andExpect(status().isUnprocessableContent());

        Map<String, Object> ok = sale(monthly, "CASH");
        ok.put("discountPaise", 7500);
        ok.put("discountReason", "Friend of owner");
        JsonNode r = sell(admin, id, ok);
        assertThat(r.get("totalPaise").asLong()).isEqualTo(150000 - 7500 + 50000);
    }

    @Test
    void superAdminMayDiscountMoreAndWaiveTheJoiningFeeWithAReason() throws Exception {
        String id = person(owner, lnx, "Big Discount");
        Map<String, Object> req = sale(monthly, "CASH");
        req.put("discountPaise", 50000);
        req.put("discountReason", "Staff family");
        req.put("waiveJoiningFee", true);
        call(post("/api/v1/people/" + id + "/memberships"), owner, req).andExpect(status().isUnprocessableContent()); // no waiver reason
        req.put("joiningFeeWaiverReason", "Staff family");
        JsonNode r = sell(owner, id, req);
        assertThat(r.get("totalPaise").asLong()).isEqualTo(100000);
        assertThat(r.get("membership").get("joiningFeePaise").asLong()).isZero();
    }

    @Test
    void discountNeedsThePermission() throws Exception {
        Staff noDiscount = locationAdmin(lnx);
        override(noDiscount, Permission.DISCOUNT_APPLY, false);
        String id = person(noDiscount, lnx, "No Discount");
        Map<String, Object> req = sale(monthly, "CASH");
        req.put("discountPaise", 1000);
        req.put("discountReason", "x");
        call(post("/api/v1/people/" + id + "/memberships"), noDiscount, req).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------- roles

    @Test
    void trainersCannotSellAndLocationAdminsStayInTheirBranch() throws Exception {
        String id = person(owner, lnx, "Guarded");
        Staff coach = trainer(lnx);
        call(post("/api/v1/people/" + id + "/memberships"), coach, sale(monthly, "CASH")).andExpect(status().isForbidden());
        Staff mdvAdmin = locationAdmin(mdv);
        call(post("/api/v1/people/" + id + "/memberships"), mdvAdmin, sale(monthly, "CASH")).andExpect(status().isNotFound());
        call(get("/api/v1/payments?locationId=" + lnx.getId()), mdvAdmin, null).andExpect(status().isForbidden());
    }

    @Test
    void trainerSeesAssignedMembersExpiryButNotTheMoney() throws Exception {
        Staff coach = trainer(lnx);
        String id = json(call(post("/api/v1/people"), owner, map("fullName", "Coached", "phone", "9876543210",
                "locationId", lnx.getId().toString(), "stage", "MEMBER", "assignedTrainerId", coach.getId().toString()))
                .andExpect(status().isCreated())).get("id").asString();
        sell(owner, id, sale(monthly, "CASH"));
        call(get("/api/v1/people/" + id + "/memberships"), coach, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].planName").value("Monthly"))
                .andExpect(jsonPath("$[0].finalPaise").doesNotExist())
                .andExpect(jsonPath("$[0].receiptNo").doesNotExist());
        call(get("/api/v1/payments"), coach, null).andExpect(status().isForbidden());
    }

    // -------------------------------------------------------------------- void

    @Test
    void voidingReversesThePaymentCancelsTheMembershipAndBringsBackTheJoiningFee() throws Exception {
        String id = person(admin, lnx, "To Void");
        JsonNode sale = sell(admin, id, sale(monthly, "CASH"));
        String paymentId = sale.get("paymentId").asString();

        call(post("/api/v1/payments/" + paymentId + "/void"), admin, map("reason", "Wrong plan")).andExpect(status().isForbidden());
        call(post("/api/v1/payments/" + paymentId + "/void"), owner, map("reason", "x")).andExpect(status().isBadRequest());
        call(post("/api/v1/payments/" + paymentId + "/void"), owner, map("reason", "Wrong plan chosen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.status").value("VOIDED"))
                .andExpect(jsonPath("$.voidReason").value("Wrong plan chosen"))
                .andExpect(jsonPath("$.reversalReceiptNo").value("LNX/" + fy() + "/000002"));
        call(post("/api/v1/payments/" + paymentId + "/void"), owner, map("reason", "Again please")).andExpect(status().isUnprocessableContent());

        call(get("/api/v1/payments?personId=" + id), owner, null)
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totals.netPaise").value(0));
        call(get("/api/v1/people/" + id + "/memberships"), owner, null)
                .andExpect(jsonPath("$[0].phase").value("CANCELLED"));
        call(get("/api/v1/people/" + id), owner, null)
                .andExpect(jsonPath("$.standing").value("NONE"))
                .andExpect(jsonPath("$.paidUntil").doesNotExist());
        // joining fee applies again because there is no live membership
        JsonNode again = sell(admin, id, sale(monthly, "UPI"));
        assertThat(again.get("totalPaise").asLong()).isEqualTo(200000);
    }

    // ------------------------------------------------------------------ extend

    @Test
    void extendingMovesTheEndAndShiftsQueuedMemberships() throws Exception {
        String id = person(admin, lnx, "Extended");
        JsonNode first = sell(admin, id, sale(monthly, "CASH"));
        sell(admin, id, sale(monthly, "CASH"));
        String firstId = first.get("membership").get("id").asString();
        call(post("/api/v1/memberships/" + firstId + "/extend"), admin, map("days", 5, "reason", "Closed for repairs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.endDate").value(today().plusMonths(1).minusDays(1).plusDays(5).toString()))
                .andExpect(jsonPath("$.extendedDays").value(5));
        call(get("/api/v1/people/" + id + "/memberships"), admin, null)
                .andExpect(jsonPath("$[0].startDate").value(today().plusMonths(1).plusDays(5).toString()));
        call(post("/api/v1/memberships/" + firstId + "/extend"), admin, map("days", 0, "reason", "none")).andExpect(status().isBadRequest());
        call(post("/api/v1/memberships/" + firstId + "/extend"), trainer(lnx), map("days", 1, "reason", "no way")).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ trials

    @Test
    void aPaidDayPassBecomesAPaymentWithAReceipt() throws Exception {
        String id = person(admin, lnx, "Day Pass Guest");
        call(post("/api/v1/people/" + id + "/trials"), admin, map("visitDate", today().toString(), "type", "DAY_PASS", "paymentMode", "UPI"))
                .andExpect(status().isOk());
        call(get("/api/v1/payments?personId=" + id), admin, null)
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].type").value("TRIAL"))
                .andExpect(jsonPath("$.content[0].amountPaise").value(20000))
                .andExpect(jsonPath("$.content[0].receiptNo").value("LNX/" + fy() + "/000001"));
    }

    // ------------------------------------------------------------- concurrency

    @Test
    void receiptNumbersStayUniqueAndGapFreeUnderParallelSales() throws Exception {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ids.add(person(admin, lnx, "Parallel " + i));
        }
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<String>> futures = new ArrayList<>();
        for (String id : ids) {
            Callable<String> task = () -> json(call(post("/api/v1/people/" + id + "/memberships"), admin, sale(monthly, "CASH"))
                    .andExpect(status().isCreated())).get("receiptNo").asString();
            futures.add(pool.submit(task));
        }
        List<String> numbers = new ArrayList<>();
        for (Future<String> f : futures) {
            numbers.add(f.get());
        }
        pool.shutdown();
        assertThat(numbers).doesNotHaveDuplicates();
        List<Integer> seqs = jdbc.queryForList("SELECT receipt_seq FROM payment ORDER BY receipt_seq", Integer.class);
        assertThat(seqs).containsExactly(1, 2, 3, 4, 5, 6, 7, 8);
    }

    @Test
    void sellingTwiceToTheSamePersonAtTheSameTimeNeverOverlaps() throws Exception {
        String id = person(admin, lnx, "Double Click");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> task = () -> call(post("/api/v1/people/" + id + "/memberships"), admin, sale(monthly, "CASH"))
                .andReturn().getResponse().getStatus();
        Future<Integer> a = pool.submit(task);
        Future<Integer> b = pool.submit(task);
        assertThat(List.of(a.get(), b.get())).containsExactlyInAnyOrder(201, 201); // serialised: the second one queues after the first
        pool.shutdown();
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT start_date, end_date FROM membership WHERE person_id = ?::uuid ORDER BY start_date", id);
        assertThat(rows).hasSize(2);
        assertThat(((java.sql.Date) rows.get(1).get("start_date")).toLocalDate())
                .isEqualTo(((java.sql.Date) rows.get(0).get("end_date")).toLocalDate().plusDays(1));
    }

    // -------------------------------------------------------------- deleting people

    @Test
    void aPersonWithoutReceiptedPaymentsCanBeDeletedAndTheirNumberReused() throws Exception {
        String id = person(admin, lnx, "Added By Mistake");
        call(post("/api/v1/people/" + id + "/notes"), admin, map("body", "called")).andExpect(status().isCreated());
        String phone = jdbc.queryForObject("SELECT phone FROM person WHERE id = ?::uuid", String.class, id);
        call(delete("/api/v1/people/" + id), admin, null).andExpect(status().isNoContent());
        call(get("/api/v1/people/" + id), admin, null).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person_note", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE action = 'PERSON_DELETED'", Integer.class)).isEqualTo(1);
        call(post("/api/v1/people"), admin, map("fullName", "Same Number Again", "phone", phone, "locationId", lnx.getId().toString()))
                .andExpect(status().isCreated());
    }

    @Test
    void aPersonWithReceiptedPaymentsCannotBeDeleted() throws Exception {
        String id = person(admin, lnx, "Paid Member");
        sell(admin, id, sale(monthly, "CASH"));
        call(delete("/api/v1/people/" + id), admin, null).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Mark them inactive")));
        call(get("/api/v1/people/" + id), admin, null).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM membership", Integer.class)).isEqualTo(1);
    }

    @Test
    void onlyThoseAllowedToDeleteCanAndOnlyAtTheirOwnBranch() throws Exception {
        String id = person(admin, lnx, "Protected");
        call(delete("/api/v1/people/" + id), trainer(lnx), null).andExpect(status().isForbidden());
        call(delete("/api/v1/people/" + id), locationAdmin(mdv), null).andExpect(status().isNotFound());
        call(delete("/api/v1/people/" + id), owner, null).andExpect(status().isNoContent());
    }

    // -------------------------------------------------------------- cash totals

    @Test
    void voidedCashLeavesTheCashTotalAtZero() throws Exception {
        String a = person(admin, lnx, "Voided Cash");
        JsonNode s = sell(admin, a, sale(monthly, "CASH"));
        call(post("/api/v1/payments/" + s.get("paymentId").asString() + "/void"), owner, map("reason", "Entered by mistake")).andExpect(status().isOk());
        call(get("/api/v1/payments?mode=CASH"), admin, null).andExpect(status().isOk()).andExpect(jsonPath("$.totals.netPaise").value(0));
    }

    // -------------------------------------------------- member list: expiry

    @Test
    void memberListFiltersByStandingExpiryRangeAndSortsByExpiry() throws Exception {
        String active = person(admin, lnx, "Active Anna");
        sell(admin, active, sale(quarterly, "CASH"));
        String expiring = person(admin, lnx, "Expiring Ed");
        Map<String, Object> older = sale(monthly, "CASH");
        older.put("startDate", today().minusDays(25).toString());
        sell(admin, expiring, older);
        String expired = person(admin, lnx, "Expired Eve");
        Map<String, Object> past = sale(monthly, "CASH");
        past.put("startDate", today().minusMonths(4).toString());
        sell(admin, expired, past);
        person(admin, lnx, "Never Nina");

        call(get("/api/v1/people?standing=ACTIVE"), admin, null).andExpect(jsonPath("$.totalElements").value(2));
        call(get("/api/v1/people?standing=EXPIRED"), admin, null).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fullName").value("Expired Eve"))
                .andExpect(jsonPath("$.content[0].daysLeft").value(org.hamcrest.Matchers.lessThan(0)));
        call(get("/api/v1/people?standing=NONE"), admin, null).andExpect(jsonPath("$.totalElements").value(1));
        call(get("/api/v1/people?expiryFrom=" + today() + "&expiryTo=" + today().plusDays(7)), admin, null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fullName").value("Expiring Ed"));
        call(get("/api/v1/people?sort=EXPIRY&standing=ACTIVE"), admin, null)
                .andExpect(jsonPath("$.content[0].fullName").value("Expiring Ed"))
                .andExpect(jsonPath("$.content[1].fullName").value("Active Anna"));
        call(get("/api/v1/people?planId=" + quarterly.getId()), admin, null).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fullName").value("Active Anna"));
    }

    // -------------------------------------------------------------- housekeeping

    @Test
    void locationWithMoneyOnRecordCannotBeDeleted() throws Exception {
        String id = person(owner, lnx, "Anchored");
        sell(owner, id, sale(monthly, "CASH"));
        call(delete("/api/v1/locations/" + lnx.getId()), owner, null).andExpect(status().isUnprocessableContent());
    }

    @Test
    void receiptPageHasEverythingItPrints() throws Exception {
        String id = person(admin, lnx, "Receipt Rita");
        JsonNode s = sell(admin, id, sale(monthly, "UPI"));
        call(get("/api/v1/payments/" + s.get("paymentId").asString()), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.gymName").value("Neelkanth Gym"))
                .andExpect(jsonPath("$.locationName").value("Laxmi Nagar"))
                .andExpect(jsonPath("$.payment.personName").value("Receipt Rita"))
                .andExpect(jsonPath("$.payment.collectedByName").isNotEmpty())
                .andExpect(jsonPath("$.planName").value("Monthly"))
                .andExpect(jsonPath("$.listPricePaise").value(150000))
                .andExpect(jsonPath("$.joiningFeePaise").value(50000));
    }

    @Test
    void auditTrailCoversSaleVoidAndExtension() throws Exception {
        String id = person(admin, lnx, "Audited Alan");
        JsonNode s = sell(admin, id, sale(monthly, "CASH"));
        call(post("/api/v1/memberships/" + s.get("membership").get("id").asString() + "/extend"), admin, map("days", 2, "reason", "Holiday")).andExpect(status().isOk());
        call(post("/api/v1/payments/" + s.get("paymentId").asString() + "/void"), owner, map("reason", "Mistake made")).andExpect(status().isOk());
        List<String> actions = jdbc.queryForList("SELECT action FROM audit_log WHERE action LIKE 'MEMBERSHIP%' OR action LIKE 'PAYMENT%' ORDER BY occurred_at, id", String.class);
        assertThat(actions).containsExactly("MEMBERSHIP_SOLD", "MEMBERSHIP_EXTENDED", "PAYMENT_VOIDED", "MEMBERSHIP_CANCELLED");
    }
}
