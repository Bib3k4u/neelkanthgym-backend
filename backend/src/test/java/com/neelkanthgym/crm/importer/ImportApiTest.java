package com.neelkanthgym.crm.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.plan.Plan;
import com.neelkanthgym.crm.plan.PlanRepository;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

class ImportApiTest extends IntegrationTest {

    @Autowired
    PlanRepository planRepository;

    Staff owner;
    Staff ravi;

    static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata"));
    }

    static String ddmmyyyy(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    @BeforeEach
    void setUp() throws Exception {
        owner = superAdmin();
        ravi = locationAdmin(lnx);
        ravi.setFullName("Ravi Kumar");
        staffRepository.saveAndFlush(ravi);
        for (String[] p : new String[][] {{"Monthly", "150000"}, {"Quarterly", "400000"}}) {
            Plan plan = planRepository.findAll().stream().filter(x -> x.getName().equals(p[0])).findFirst().orElseThrow();
            call(put("/api/v1/plans/" + plan.getId() + "/locations/" + lnx.getId()), owner,
                    map("available", true, "amountPaise", Long.parseLong(p[1]))).andExpect(status().isOk());
        }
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

    static Map<String, Object> row(String name, String phone, String plan, String start, String by, String mode, String amount) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("phone", phone);
        m.put("plan", plan);
        m.put("startDate", start);
        m.put("collectedBy", by);
        m.put("paymentMode", mode);
        if (amount != null) {
            m.put("amount", amount);
        }
        return m;
    }

    Map<String, Object> request(Object... rows) {
        List<Object> list = new ArrayList<>(List.of(rows));
        return map("locationId", lnx.getId().toString(), "rows", list);
    }

    Map<String, Object> goodRow(String name, String phone) {
        return row(name, phone, "3 months", ddmmyyyy(today().minusDays(20)), "Ravi Kumar", "UPI", null);
    }

    // ------------------------------------------------------------------ dry run

    @Test
    void dryRunCalculatesExpiryAndResolvesPlanAndCollector() throws Exception {
        LocalDate start = today().minusDays(20);
        call(post("/api/v1/imports/dry-run"), owner, request(goodRow("Amit Singh", "98100 00001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.okCount").value(1))
                .andExpect(jsonPath("$.rows[0].status").value("OK"))
                .andExpect(jsonPath("$.rows[0].phone").value("+919810000001"))
                .andExpect(jsonPath("$.rows[0].planName").value("Quarterly"))
                .andExpect(jsonPath("$.rows[0].startDate").value(start.toString()))
                .andExpect(jsonPath("$.rows[0].endDate").value(start.plusMonths(3).minusDays(1).toString()))
                .andExpect(jsonPath("$.rows[0].amountPaise").value(400000))
                .andExpect(jsonPath("$.rows[0].amountGiven").value(false))
                .andExpect(jsonPath("$.rows[0].mode").value("UPI"))
                .andExpect(jsonPath("$.rows[0].collectedByName").value("Ravi Kumar"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person", Integer.class)).isZero(); // a dry run writes nothing
    }

    @Test
    void dryRunReportsEveryKindOfProblemPerRow() throws Exception {
        String ok = ddmmyyyy(today().minusDays(5));
        call(post("/api/v1/people"), owner, map("fullName", "Existing Person", "phone", "9810000099", "locationId", lnx.getId().toString()))
                .andExpect(status().isCreated());
        JsonNode result = json(call(post("/api/v1/imports/dry-run"), owner, request(
                row("", "9810000010", "monthly", ok, "Ravi Kumar", "cash", null),                      // 1 no name
                row("No Phone", "", "monthly", ok, "Ravi Kumar", "cash", null),                        // 2 no phone
                row("Bad Phone", "12345", "monthly", ok, "Ravi Kumar", "cash", null),                  // 3 bad phone
                row("Existing Again", "98100 00099", "monthly", ok, "Ravi Kumar", "cash", null),       // 4 in system
                row("First Copy", "9810000020", "monthly", ok, "Ravi Kumar", "cash", null),            // 5 fine
                row("Second Copy", "9810000020", "monthly", ok, "Ravi Kumar", "cash", null),           // 6 dup in file
                row("Bad Plan", "9810000030", "platinum", ok, "Ravi Kumar", "cash", null),             // 7
                row("No Price", "9810000031", "yearly", ok, "Ravi Kumar", "cash", null),               // 8 yearly has no price here
                row("Bad Date", "9810000032", "monthly", "31/02/2026", "Ravi Kumar", "cash", null),    // 9
                row("Future Date", "9810000033", "monthly", ddmmyyyy(today().plusYears(1)), "Ravi Kumar", "cash", null), // 10
                row("Bad Mode", "9810000034", "monthly", ok, "Ravi Kumar", "barter", null),            // 11
                row("Ghost Staff", "9810000035", "monthly", ok, "Nobody Here", "cash", null),          // 12
                row("No Collector", "9810000036", "monthly", ok, "", "cash", null),                    // 13
                row("Bad Amount", "9810000037", "monthly", ok, "Ravi Kumar", "cash", "abc"),           // 14
                row("Typed Amount", "9810000038", "yearly", ok, "ravi kumar", "Cash", "₹12,000")))   // 15 amount rescues the unpriced plan
                .andExpect(status().isOk()));
        assertThat(result.get("okCount").asInt()).isEqualTo(2);
        assertThat(result.get("errorCount").asInt()).isEqualTo(13);
        JsonNode rows = result.get("rows");
        String[] expected = {"Enter a name", "Enter a phone number", "not valid", "Already in the system as Existing Person", null,
                "Same phone number as row 5", "No plan called", "No price is set for Yearly", "not a date", "looks wrong",
                "is not Cash, UPI", "No staff member named", "Enter who collected", "Amount must be", null};
        for (int i = 0; i < expected.length; i++) {
            if (expected[i] == null) {
                assertThat(rows.get(i).get("status").asString()).as("row " + (i + 1)).isEqualTo("OK");
            } else {
                assertThat(rows.get(i).get("errors").toString()).as("row " + (i + 1)).contains(expected[i]);
            }
        }
        assertThat(rows.get(14).get("amountPaise").asLong()).isEqualTo(1200000);
        assertThat(rows.get(14).get("amountGiven").asBoolean()).isTrue();
    }

    @Test
    void collectorCanBeFoundByUsernameAndDuplicateNamesAreFlagged() throws Exception {
        String ok = ddmmyyyy(today().minusDays(5));
        call(post("/api/v1/imports/dry-run"), owner, request(row("By Username", "9810000041", "1 month", ok, ravi.getUsername(), "cash", null)))
                .andExpect(jsonPath("$.rows[0].status").value("OK"));
        Staff twin = locationAdmin(lnx);
        twin.setFullName("ravi  kumar");
        staffRepository.saveAndFlush(twin);
        call(post("/api/v1/imports/dry-run"), owner, request(row("Twin", "9810000042", "1 month", ok, "Ravi Kumar", "cash", null)))
                .andExpect(jsonPath("$.rows[0].errors[0]").value(org.hamcrest.Matchers.containsString("More than one staff member")));
    }

    @Test
    void namesLongerThanFiftyCharactersAreFlagged() throws Exception {
        String ok = ddmmyyyy(today().minusDays(5));
        call(post("/api/v1/imports/dry-run"), owner, request(row("N".repeat(51), "9810000051", "1 month", ok, "Ravi Kumar", "cash", null)))
                .andExpect(jsonPath("$.rows[0].errors[0]").value(org.hamcrest.Matchers.containsString("at most 50")));
        call(post("/api/v1/imports/dry-run"), owner, request(row("N".repeat(50), "9810000052", "1 month", ok, "Ravi Kumar", "cash", null)))
                .andExpect(jsonPath("$.rows[0].status").value("OK"));
    }

    @Test
    void theSamePhoneImportedTwiceAtTheSameInstantNeverMakesTwoPeople() throws Exception {
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            java.util.List<java.util.concurrent.Future<Integer>> results = new java.util.ArrayList<>();
            for (int i = 0; i < 4; i++) {
                int n = i;
                results.add(pool.submit(() -> call(post("/api/v1/imports"), owner, request(goodRow("Racer " + n, "9810000077")))
                        .andReturn().getResponse().getStatus()));
            }
            int created = 0;
            for (var f : results) {
                int status = f.get();
                assertThat(status).isIn(201, 409, 422);
                if (status == 201) {
                    created++;
                }
            }
            assertThat(created).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person WHERE phone = '+919810000077'", Integer.class)).isEqualTo(1);
    }

    // ------------------------------------------------------------------- commit

    @Test
    void commitCreatesMembersMembershipsAndLegacyPayments() throws Exception {
        LocalDate start = today().minusDays(20);
        JsonNode result = json(call(post("/api/v1/imports"), owner, request(
                goodRow("Amit Singh", "9810000001"),
                row("Bina Devi", "9810000002", "monthly", ddmmyyyy(today().minusMonths(4)), "Ravi Kumar", "Cash", "1400")))
                .andExpect(status().isCreated()));
        assertThat(result.get("imported").asInt()).isEqualTo(2);
        String batchId = result.get("batchId").asString();

        // Amit: active member until start + 3 months - 1 day
        call(get("/api/v1/people?q=Amit"), owner, null)
                .andExpect(jsonPath("$.content[0].stage").value("MEMBER"))
                .andExpect(jsonPath("$.content[0].standing").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].planName").value("Quarterly"))
                .andExpect(jsonPath("$.content[0].paidUntil").value(start.plusMonths(3).minusDays(1).toString()));
        // Bina: imported as already expired
        call(get("/api/v1/people?q=Bina"), owner, null).andExpect(jsonPath("$.content[0].standing").value("EXPIRED"));

        // legacy payments: no receipt, collected by the named staff member, dated at the plan start
        call(get("/api/v1/payments?legacy=true"), owner, null)
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].receiptNo").doesNotExist())
                .andExpect(jsonPath("$.content[0].collectedById").value(ravi.getId().toString()))
                .andExpect(jsonPath("$.content[0].legacy").value(true));
        // an amount that was not typed is stored but left out of revenue
        assertThat(jdbc.queryForObject("SELECT amount_known FROM payment p JOIN person pe ON pe.id = p.person_id WHERE pe.full_name = 'Amit Singh'", Boolean.class)).isFalse();
        assertThat(jdbc.queryForObject("SELECT amount_known FROM payment p JOIN person pe ON pe.id = p.person_id WHERE pe.full_name = 'Bina Devi'", Boolean.class)).isTrue();
        call(get("/api/v1/payments?legacy=true"), owner, null).andExpect(jsonPath("$.totals.netPaise").value(140000));
        // imported payments are dated in the past, so nothing counts as taken today
        call(get("/api/v1/dashboard"), owner, null).andExpect(jsonPath("$.collections.todayPaise").value(0));

        call(get("/api/v1/imports"), owner, null).andExpect(jsonPath("$[0].id").value(batchId))
                .andExpect(jsonPath("$[0].rowsImported").value(2)).andExpect(jsonPath("$[0].status").value("COMMITTED"));
    }

    @Test
    void commitRefusesBadRowsUnlessToldToSkipThem() throws Exception {
        Map<String, Object> req = request(goodRow("Good One", "9810000051"), row("Bad One", "9810000052", "nope", "01/01/2026", "Ravi Kumar", "cash", null));
        call(post("/api/v1/imports"), owner, req).andExpect(status().isUnprocessableContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person", Integer.class)).isZero();
        req.put("skipInvalid", true);
        call(post("/api/v1/imports"), owner, req).andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1)).andExpect(jsonPath("$.skipped").value(1));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person", Integer.class)).isEqualTo(1);
    }

    @Test
    void importedMembersCanBeEditedAndRenewedWithoutAJoiningFee() throws Exception {
        call(put("/api/v1/locations/" + lnx.getId() + "/fees"), owner, map("joiningFeePaise", 50000)).andExpect(status().isOk());
        call(post("/api/v1/imports"), owner, request(row("Old Timer", "9810000061", "monthly", ddmmyyyy(today().minusMonths(3)), "Ravi Kumar", "cash", null)))
                .andExpect(status().isCreated());
        String id = json(call(get("/api/v1/people?q=Old"), owner, null)).get("content").get(0).get("id").asString();
        call(put("/api/v1/people/" + id), ravi, map("fullName", "Old Timer", "phone", "9810000061", "email", "old@example.com", "whatsappConsent", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("old@example.com"));
        Plan monthly = planRepository.findAll().stream().filter(p -> p.getName().equals("Monthly")).findFirst().orElseThrow();
        call(post("/api/v1/people/" + id + "/memberships"), ravi, map("planId", monthly.getId().toString(), "paymentMode", "CASH"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPaise").value(150000)) // no joining fee: they already had a membership
                .andExpect(jsonPath("$.membership.startDate").value(today().toString()));
    }

    // ----------------------------------------------------------------- rollback

    @Test
    void rollbackRemovesTheWholeBatch() throws Exception {
        String batchId = json(call(post("/api/v1/imports"), owner, request(goodRow("Rollme One", "9810000071"), goodRow("Rollme Two", "9810000072")))
                .andExpect(status().isCreated())).get("batchId").asString();
        call(post("/api/v1/imports/" + batchId + "/rollback"), owner, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ROLLED_BACK"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM membership", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment", Integer.class)).isZero();
        call(post("/api/v1/imports/" + batchId + "/rollback"), owner, null).andExpect(status().isUnprocessableContent());
        // the numbers can be imported again
        call(post("/api/v1/imports"), owner, request(goodRow("Rollme One", "9810000071"))).andExpect(status().isCreated());
    }

    @Test
    void anImportedMemberCanBeDeletedWithTheirImportedPayment() throws Exception {
        call(post("/api/v1/imports"), owner, request(goodRow("Import Delete", "9810000081"))).andExpect(status().isCreated());
        String id = jdbc.queryForObject("SELECT id::text FROM person WHERE phone = '+919810000081'", String.class);
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/people/" + id), owner, null).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM membership", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment", Integer.class)).isZero();
    }

    @Test
    void rollbackIsRefusedOnceAMemberHasBeenChanged() throws Exception {
        String batchId = json(call(post("/api/v1/imports"), owner, request(goodRow("Touched", "9810000081")))
                .andExpect(status().isCreated())).get("batchId").asString();
        String id = json(call(get("/api/v1/people?q=Touched"), owner, null)).get("content").get(0).get("id").asString();
        call(post("/api/v1/people/" + id + "/notes"), owner, map("body", "Called him")).andExpect(status().isCreated());
        call(post("/api/v1/imports/" + batchId + "/rollback"), owner, null).andExpect(status().isUnprocessableContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person", Integer.class)).isEqualTo(1);
    }

    // -------------------------------------------------------------------- access

    @Test
    void importIsScopedToTheCallersLocationsAndRoles() throws Exception {
        call(post("/api/v1/imports/dry-run"), ravi, request(goodRow("By Admin", "9810000091"))).andExpect(status().isOk());
        Staff mdvAdmin = locationAdmin(mdv);
        call(post("/api/v1/imports/dry-run"), mdvAdmin, request(goodRow("Wrong Branch", "9810000092"))).andExpect(status().isForbidden());
        call(post("/api/v1/imports/dry-run"), trainer(lnx), request(goodRow("By Trainer", "9810000093"))).andExpect(status().isForbidden());
        call(post("/api/v1/imports"), ravi, map("locationId", lnx.getId().toString(), "rows", List.of())).andExpect(status().isBadRequest());
        String batchId = json(call(post("/api/v1/imports"), ravi, request(goodRow("Admin Import", "9810000094"))).andExpect(status().isCreated())).get("batchId").asString();
        call(post("/api/v1/imports/" + batchId + "/rollback"), mdvAdmin, null).andExpect(status().isForbidden());
        call(get("/api/v1/imports"), mdvAdmin, null).andExpect(jsonPath("$.length()").value(0));
        call(get("/api/v1/imports"), ravi, null).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void auditRowsAreWritten() throws Exception {
        String batchId = json(call(post("/api/v1/imports"), owner, request(goodRow("Audit One", "9810000095"))).andExpect(status().isCreated())).get("batchId").asString();
        call(post("/api/v1/imports/" + batchId + "/rollback"), owner, null).andExpect(status().isOk());
        assertThat(jdbc.queryForList("SELECT action FROM audit_log WHERE entity_type = 'IMPORT' ORDER BY occurred_at, id", String.class))
                .containsExactly("IMPORT_COMMITTED", "IMPORT_ROLLED_BACK");
    }
}
