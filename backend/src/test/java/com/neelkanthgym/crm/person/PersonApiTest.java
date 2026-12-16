package com.neelkanthgym.crm.person;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

class PersonApiTest extends IntegrationTest {

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata"));
    }

    private ResultActions call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, Staff who, Object payload) throws Exception {
        req.header(HttpHeaders.AUTHORIZATION, bearer(who));
        if (payload != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body(payload));
        }
        return mvc.perform(req);
    }

    private Map<String, Object> newPerson(String name, String phone, UUID locationId) {
        return map("fullName", name, "phone", phone, "locationId", locationId.toString());
    }

    private JsonNode json(ResultActions r) throws Exception {
        return jsonMapper.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String create(Staff who, Map<String, Object> payload) throws Exception {
        return json(call(post("/api/v1/people"), who, payload).andExpect(status().isCreated())).get("id").asString();
    }

    // ------------------------------------------------------------------ create

    @Test
    void addsALeadWithOnlyNameAndPhone() throws Exception {
        Staff admin = locationAdmin(lnx);
        call(post("/api/v1/people"), admin, newPerson("  Rahul   Sharma ", "98100 11111", lnx.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Rahul Sharma"))
                .andExpect(jsonPath("$.phone").value("+919810011111"))
                .andExpect(jsonPath("$.stage").value("LEAD"))
                .andExpect(jsonPath("$.followUpStatus").value("NEW"))
                .andExpect(jsonPath("$.whatsappConsent").value(false))
                .andExpect(jsonPath("$.trials.length()").value(0));
    }

    @Test
    void namePhoneAndLocationAreRequired() throws Exception {
        Staff admin = locationAdmin(lnx);
        call(post("/api/v1/people"), admin, map("phone", "9810011111", "locationId", lnx.getId().toString()))
                .andExpect(status().isBadRequest());
        call(post("/api/v1/people"), admin, map("fullName", "No Phone", "locationId", lnx.getId().toString()))
                .andExpect(status().isBadRequest());
        call(post("/api/v1/people"), admin, map("fullName", "No Location", "phone", "9810011111"))
                .andExpect(status().isBadRequest());
        call(post("/api/v1/people"), admin, newPerson("Bad Phone", "12", lnx.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addsAMemberDirectlyWithAllDetails() throws Exception {
        Staff admin = locationAdmin(lnx);
        Staff coach = trainer(lnx);
        Map<String, Object> req = newPerson("Anita Verma", "+91 98100 22222", lnx.getId());
        req.put("stage", "MEMBER");
        req.put("email", "Anita@Example.com");
        req.put("gender", "FEMALE");
        req.put("dateOfBirth", "1995-04-12");
        req.put("address", "B-12, Laxmi Nagar");
        req.put("emergencyContactName", "Raj Verma");
        req.put("emergencyContactPhone", "98100 33333");
        req.put("source", "PARTNER");
        req.put("partnerName", "Corporate Tie-up");
        req.put("assignedTrainerId", coach.getId().toString());
        req.put("whatsappConsent", true);
        req.put("notes", "Prefers mornings");
        call(post("/api/v1/people"), admin, req)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stage").value("MEMBER"))
                .andExpect(jsonPath("$.joinedOn").value(today().toString()))
                .andExpect(jsonPath("$.email").value("anita@example.com"))
                .andExpect(jsonPath("$.emergencyContactPhone").value("+919810033333"))
                .andExpect(jsonPath("$.partnerName").value("Corporate Tie-up"))
                .andExpect(jsonPath("$.assignedTrainerId").value(coach.getId().toString()))
                .andExpect(jsonPath("$.trainerName").isNotEmpty())
                .andExpect(jsonPath("$.whatsappConsent").value(true));
    }

    @Test
    void partnerNameIsOnlyKeptForPartnerSource() throws Exception {
        Staff admin = locationAdmin(lnx);
        Map<String, Object> req = newPerson("Walk In", "9810044444", lnx.getId());
        req.put("source", "WALK_IN");
        req.put("partnerName", "Ignored");
        call(post("/api/v1/people"), admin, req).andExpect(status().isCreated())
                .andExpect(jsonPath("$.partnerName").doesNotExist());
    }

    @Test
    void duplicatePhoneIsRefusedAndNamesTheExistingPerson() throws Exception {
        Staff admin = locationAdmin(lnx);
        create(admin, newPerson("First Person", "9810055555", lnx.getId()));
        call(post("/api/v1/people"), admin, newPerson("Second Person", "+91 98100 55555", lnx.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_VALUE"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("First Person")));
    }

    @Test
    void everySpellingOfTheSameNumberIsTheSamePerson() throws Exception {
        Staff admin = locationAdmin(lnx);
        create(admin, newPerson("Original", "9810012121", lnx.getId()));
        for (String spelling : List.of("09810012121", "+91 98100 12121", "91-9810012121", "98100-12121", "+919810012121")) {
            call(post("/api/v1/people"), admin, newPerson("Copy", spelling, lnx.getId())).andExpect(status().isConflict());
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person WHERE phone = '+919810012121'", Integer.class)).isEqualTo(1);
    }

    @Test
    void sameNumberAddedAtTheSameInstantCreatesExactlyOnePerson() throws Exception {
        Staff admin = locationAdmin(lnx);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            List<java.util.concurrent.Future<Integer>> results = new java.util.ArrayList<>();
            for (int i = 0; i < 8; i++) {
                int n = i;
                results.add(pool.submit(() -> call(post("/api/v1/people"), admin, newPerson("Racer " + n, "9810013131", lnx.getId()))
                        .andReturn().getResponse().getStatus()));
            }
            int created = 0;
            for (var f : results) {
                int status = f.get();
                assertThat(status).isIn(201, 409);
                if (status == 201) {
                    created++;
                }
            }
            assertThat(created).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM person WHERE phone = '+919810013131'", Integer.class)).isEqualTo(1);
    }

    @Test
    void namesLongerThanFiftyCharactersAreRefused() throws Exception {
        Staff admin = locationAdmin(lnx);
        call(post("/api/v1/people"), admin, newPerson("A".repeat(51), "9810014141", lnx.getId())).andExpect(status().isBadRequest());
        call(post("/api/v1/people"), admin, newPerson("A".repeat(50), "9810014141", lnx.getId())).andExpect(status().isCreated());
    }

    @Test
    void duplicateAtAnotherLocationDoesNotRevealWho() throws Exception {
        Staff lnxAdmin = locationAdmin(lnx);
        Staff mdvAdmin = locationAdmin(mdv);
        create(lnxAdmin, newPerson("Secret Person", "9810066666", lnx.getId()));
        call(post("/api/v1/people"), mdvAdmin, newPerson("Other", "9810066666", mdv.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Secret"))));
        call(get("/api/v1/people/by-phone?phone=9810066666"), mdvAdmin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.person").doesNotExist());
        call(get("/api/v1/people/by-phone?phone=9810066666"), lnxAdmin, null)
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.person.fullName").value("Secret Person"));
        call(get("/api/v1/people/by-phone?phone=9810077777"), lnxAdmin, null)
                .andExpect(jsonPath("$.exists").value(false));
    }

    @Test
    void trainerMustWorkAtThePersonsLocation() throws Exception {
        Staff admin = locationAdmin(lnx);
        Staff otherBranchTrainer = trainer(mdv);
        Map<String, Object> req = newPerson("Wrong Trainer", "9810088888", lnx.getId());
        req.put("assignedTrainerId", otherBranchTrainer.getId().toString());
        call(post("/api/v1/people"), admin, req).andExpect(status().isUnprocessableContent());
        Map<String, Object> notATrainer = newPerson("Not A Trainer", "9810088889", lnx.getId());
        notATrainer.put("assignedTrainerId", locationAdmin(lnx).getId().toString());
        call(post("/api/v1/people"), admin, notATrainer).andExpect(status().isUnprocessableContent());
    }

    @Test
    void cannotAddAtALocationOutsideYourOwnOrAnInactiveOne() throws Exception {
        Staff lnxAdmin = locationAdmin(lnx);
        call(post("/api/v1/people"), lnxAdmin, newPerson("Elsewhere", "9810099991", mdv.getId()))
                .andExpect(status().isForbidden());
        Staff sa = superAdmin();
        call(post("/api/v1/locations/" + mdv.getId() + "/deactivate"), sa, null).andExpect(status().isOk());
        call(post("/api/v1/people"), sa, newPerson("Closed Branch", "9810099992", mdv.getId()))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void aNewPersonCannotStartAsATrial() throws Exception {
        Staff admin = locationAdmin(lnx);
        Map<String, Object> req = newPerson("Trial Start", "9810099993", lnx.getId());
        req.put("stage", "TRIAL");
        call(post("/api/v1/people"), admin, req).andExpect(status().isUnprocessableContent());
    }

    // -------------------------------------------------------------- permissions

    @Test
    void trainersCannotAddOrEdit() throws Exception {
        Staff coach = trainer(lnx);
        call(post("/api/v1/people"), coach, newPerson("Nope", "9810012121", lnx.getId())).andExpect(status().isForbidden());
        call(get("/api/v1/people/trainer-options?locationId=" + lnx.getId()), coach, null).andExpect(status().isForbidden());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/people")).andExpect(status().isUnauthorized());
    }

    @Test
    void permissionOverrideStopsALocationAdminAdding() throws Exception {
        Staff admin = locationAdmin(lnx);
        admin.getPermissionOverrides().put(Permission.MEMBER_CREATE, false);
        admin.getPermissionOverrides().put(Permission.LEAD_MANAGE, false);
        staffRepository.saveAndFlush(admin);
        cacheManager.getCache(com.neelkanthgym.crm.config.CacheConfig.STAFF_PRINCIPALS).evict(admin.getId());
        call(post("/api/v1/people"), admin, newPerson("Blocked", "9810013131", lnx.getId())).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ search

    @Test
    void searchesByNameOrPhoneAndFilters() throws Exception {
        Staff sa = superAdmin();
        Staff coach = trainer(lnx);
        create(sa, newPerson("Rahul Kumar", "9810000001", lnx.getId()));
        create(sa, newPerson("Rohit Kumar", "9810000002", mdv.getId()));
        Map<String, Object> member = newPerson("Sneha Rao", "9820000003", lnx.getId());
        member.put("stage", "MEMBER");
        member.put("assignedTrainerId", coach.getId().toString());
        member.put("source", "INSTAGRAM");
        create(sa, member);

        call(get("/api/v1/people?q=kumar"), sa, null).andExpect(jsonPath("$.totalElements").value(2));
        call(get("/api/v1/people?q=rahul"), sa, null).andExpect(jsonPath("$.totalElements").value(1));
        call(get("/api/v1/people?q=98200"), sa, null).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fullName").value("Sneha Rao"));
        call(get("/api/v1/people?locationId=" + mdv.getId()), sa, null).andExpect(jsonPath("$.totalElements").value(1));
        call(get("/api/v1/people?stage=MEMBER"), sa, null).andExpect(jsonPath("$.totalElements").value(1));
        call(get("/api/v1/people?stage=LEAD"), sa, null).andExpect(jsonPath("$.totalElements").value(2));
        call(get("/api/v1/people?trainerId=" + coach.getId()), sa, null).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].trainerName").isNotEmpty());
        call(get("/api/v1/people?source=INSTAGRAM"), sa, null).andExpect(jsonPath("$.totalElements").value(1));
        call(get("/api/v1/people?q=zzz"), sa, null).andExpect(jsonPath("$.totalElements").value(0));
        call(get("/api/v1/people?sort=NAME"), sa, null).andExpect(jsonPath("$.content[0].fullName").value("Rahul Kumar"));
    }

    @Test
    void paginatesLargeListsAndCapsPageSize() throws Exception {
        Staff admin = locationAdmin(lnx);
        for (int i = 0; i < 25; i++) {
            Person p = new Person();
            p.setFullName("Bulk Person " + String.format("%02d", i));
            p.setPhone("+91970000" + String.format("%04d", i));
            p.setLocationId(lnx.getId());
            p.setStage(PersonStage.LEAD);
            p.setFollowUpStatus(FollowUpStatus.NEW);
            personRepository.save(p);
        }
        call(get("/api/v1/people?size=10&page=0&sort=NAME"), admin, null)
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].fullName").value("Bulk Person 00"));
        call(get("/api/v1/people?size=10&page=2&sort=NAME"), admin, null)
                .andExpect(jsonPath("$.content.length()").value(5));
        call(get("/api/v1/people?size=5000"), admin, null)
                .andExpect(jsonPath("$.size").value(100));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private PersonRepository personRepository;

    @Test
    void locationAdminOnlySeesOwnBranch() throws Exception {
        Staff sa = superAdmin();
        Staff lnxAdmin = locationAdmin(lnx);
        String mine = create(sa, newPerson("Mine", "9810000011", lnx.getId()));
        String theirs = create(sa, newPerson("Theirs", "9810000012", mdv.getId()));
        call(get("/api/v1/people"), lnxAdmin, null).andExpect(jsonPath("$.totalElements").value(1));
        call(get("/api/v1/people?locationId=" + mdv.getId()), lnxAdmin, null).andExpect(jsonPath("$.totalElements").value(0));
        call(get("/api/v1/people/" + mine), lnxAdmin, null).andExpect(status().isOk());
        call(get("/api/v1/people/" + theirs), lnxAdmin, null).andExpect(status().isNotFound());
        call(put("/api/v1/people/" + theirs), lnxAdmin, updateBody("Hacked", "9810000012")).andExpect(status().isNotFound());
        call(post("/api/v1/people/" + theirs + "/notes"), lnxAdmin, map("body", "x")).andExpect(status().isNotFound());
        call(post("/api/v1/people/" + theirs + "/transfer"), lnxAdmin, map("toLocationId", lnx.getId().toString())).andExpect(status().isNotFound());
    }

    @Test
    void trainerOnlySeesAssignedPeople() throws Exception {
        Staff sa = superAdmin();
        Staff coach = trainer(lnx);
        Staff otherCoach = trainer(lnx);
        Map<String, Object> a = newPerson("Assigned To Coach", "9810000021", lnx.getId());
        a.put("stage", "MEMBER");
        a.put("assignedTrainerId", coach.getId().toString());
        String assigned = create(sa, a);
        Map<String, Object> b = newPerson("Assigned To Other", "9810000022", lnx.getId());
        b.put("stage", "MEMBER");
        b.put("assignedTrainerId", otherCoach.getId().toString());
        String notMine = create(sa, b);
        create(sa, newPerson("Unassigned", "9810000023", lnx.getId()));

        call(get("/api/v1/people"), coach, null).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fullName").value("Assigned To Coach"));
        call(get("/api/v1/people?q=other"), coach, null).andExpect(jsonPath("$.totalElements").value(0));
        call(get("/api/v1/people/" + assigned), coach, null).andExpect(status().isOk());
        call(get("/api/v1/people/" + notMine), coach, null).andExpect(status().isNotFound());
        call(put("/api/v1/people/" + assigned), coach, updateBody("Changed", "9810000021")).andExpect(status().isForbidden());
        call(get("/api/v1/people/by-phone?phone=9810000022"), coach, null).andExpect(status().isForbidden());
    }

    @Test
    void trainerLosesAccessOnceMovedToAnotherBranch() throws Exception {
        Staff sa = superAdmin();
        Staff coach = trainer(lnx);
        Map<String, Object> a = newPerson("Will Move", "9810000031", lnx.getId());
        a.put("stage", "MEMBER");
        a.put("assignedTrainerId", coach.getId().toString());
        String id = create(sa, a);
        call(post("/api/v1/people/" + id + "/transfer"), sa, map("toLocationId", mdv.getId().toString(), "reason", "Moved house"))
                .andExpect(status().isOk());
        call(get("/api/v1/people/" + id), coach, null).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ update

    private Map<String, Object> updateBody(String name, String phone) {
        return map("fullName", name, "phone", phone, "whatsappConsent", false);
    }

    @Test
    void updatesDetailsAndKeepsPhoneUnique() throws Exception {
        Staff admin = locationAdmin(lnx);
        String a = create(admin, newPerson("Person A", "9810000041", lnx.getId()));
        create(admin, newPerson("Person B", "9810000042", lnx.getId()));
        call(put("/api/v1/people/" + a), admin, updateBody("Person A Renamed", "9810000041"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Person A Renamed"));
        call(put("/api/v1/people/" + a), admin, updateBody("Person A", "98100 00043"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.phone").value("+919810000043"));
        call(put("/api/v1/people/" + a), admin, updateBody("Person A", "9810000042"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_VALUE"));
        Integer audits = jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE entity_type='PERSON' AND entity_id=?::uuid", Integer.class, a);
        assertThat(audits).isEqualTo(3); // created + 2 updates
    }

    // --------------------------------------------------------------- follow-up

    @Test
    void followUpStatusAndDate() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = create(admin, newPerson("Follow Me", "9810000051", lnx.getId()));
        call(put("/api/v1/people/" + id + "/follow-up"), admin, map("status", "WILL_JOIN", "date", today().plusDays(3).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followUpStatus").value("WILL_JOIN"))
                .andExpect(jsonPath("$.followUpDate").value(today().plusDays(3).toString()));
        call(put("/api/v1/people/" + id + "/follow-up"), admin, map("status", "CONTACTED", "date", today().minusDays(1).toString()))
                .andExpect(status().isUnprocessableContent());
        call(get("/api/v1/people?followUpDue=true"), admin, null).andExpect(jsonPath("$.totalElements").value(0));
        call(put("/api/v1/people/" + id + "/follow-up"), admin, map("status", "CONTACTED", "date", today().toString()))
                .andExpect(status().isOk());
        call(get("/api/v1/people?followUpDue=true"), admin, null).andExpect(jsonPath("$.totalElements").value(1));
        call(put("/api/v1/people/" + id + "/follow-up"), admin, map("status", "NOT_INTERESTED"))
                .andExpect(status().isOk());
        call(get("/api/v1/people?followUpDue=true"), admin, null).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void followUpIsNotForMembers() throws Exception {
        Staff admin = locationAdmin(lnx);
        Map<String, Object> m = newPerson("Already Member", "9810000052", lnx.getId());
        m.put("stage", "MEMBER");
        String id = create(admin, m);
        call(put("/api/v1/people/" + id + "/follow-up"), admin, map("status", "CONTACTED"))
                .andExpect(status().isUnprocessableContent());
    }

    // ------------------------------------------------------------------ trials

    @Test
    void freeTrialMovesALeadToTrial() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = create(admin, newPerson("Trial Person", "9810000061", lnx.getId()));
        call(post("/api/v1/people/" + id + "/trials"), admin, map("visitDate", today().toString(), "type", "FREE", "notes", "Liked it"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("TRIAL"))
                .andExpect(jsonPath("$.trials.length()").value(1))
                .andExpect(jsonPath("$.trials[0].type").value("FREE"))
                .andExpect(jsonPath("$.trials[0].feePaise").value(0))
                .andExpect(jsonPath("$.trials[0].recordedBy").isNotEmpty());
    }

    @Test
    void dayPassDefaultsToTheLocationsDayPassFeeAndNeedsAPaymentMode() throws Exception {
        Staff sa = superAdmin();
        call(put("/api/v1/locations/" + lnx.getId() + "/fees"), sa, map("dayPassFeePaise", 20000)).andExpect(status().isOk());
        Staff admin = locationAdmin(lnx);
        String id = create(admin, newPerson("Day Pass", "9810000062", lnx.getId()));
        // fee defaults to the branch's day pass fee, which is paid, so a payment mode is needed
        call(post("/api/v1/people/" + id + "/trials"), admin, map("visitDate", today().toString(), "type", "DAY_PASS"))
                .andExpect(status().isUnprocessableContent());
        call(post("/api/v1/people/" + id + "/trials"), admin,
                map("visitDate", today().toString(), "type", "DAY_PASS", "paymentMode", "CASH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("TRIAL"))
                .andExpect(jsonPath("$.trials[0].feePaise").value(20000))
                .andExpect(jsonPath("$.trials[0].paymentMode").value("CASH"));
        // an explicit fee (e.g. a negotiated discount) overrides the default
        call(post("/api/v1/people/" + id + "/trials"), admin,
                map("visitDate", today().toString(), "type", "DAY_PASS", "feePaise", 15000, "paymentMode", "UPI"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trials.length()").value(2));
        // a free day pass (fee 0) needs no payment mode
        call(post("/api/v1/people/" + id + "/trials"), admin,
                map("visitDate", today().toString(), "type", "DAY_PASS", "feePaise", 0))
                .andExpect(status().isOk());
    }

    @Test
    void trialDateMustBeReasonable() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = create(admin, newPerson("Date Check", "9810000063", lnx.getId()));
        call(post("/api/v1/people/" + id + "/trials"), admin, map("visitDate", today().plusDays(200).toString(), "type", "FREE"))
                .andExpect(status().isUnprocessableContent());
        call(post("/api/v1/people/" + id + "/trials"), admin, map("visitDate", today().minusDays(800).toString(), "type", "FREE"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void trialsAreNotForMembers() throws Exception {
        Staff admin = locationAdmin(lnx);
        Map<String, Object> m = newPerson("Full Member", "9810000064", lnx.getId());
        m.put("stage", "MEMBER");
        String id = create(admin, m);
        call(post("/api/v1/people/" + id + "/trials"), admin, map("visitDate", today().toString(), "type", "FREE"))
                .andExpect(status().isUnprocessableContent());
    }

    // ------------------------------------------------------------------- stage

    @Test
    void stageTransitions() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = create(admin, newPerson("Journey", "9810000071", lnx.getId()));
        call(post("/api/v1/people/" + id + "/stage"), admin, map("stage", "TRIAL")).andExpect(status().isUnprocessableContent());
        call(post("/api/v1/people/" + id + "/stage"), admin, map("stage", "MEMBER")).andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("MEMBER"))
                .andExpect(jsonPath("$.joinedOn").value(today().toString()))
                .andExpect(jsonPath("$.followUpStatus").value("JOINED"));
        call(post("/api/v1/people/" + id + "/stage"), admin, map("stage", "LEAD")).andExpect(status().isUnprocessableContent());
        call(post("/api/v1/people/" + id + "/stage"), admin, map("stage", "MEMBER")).andExpect(status().isUnprocessableContent());
        call(post("/api/v1/people/" + id + "/stage"), admin, map("stage", "INACTIVE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("INACTIVE"));
        call(post("/api/v1/people/" + id + "/stage"), admin, map("stage", "LEAD")).andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("LEAD"));
    }

    @Test
    void trialPersonCanJoin() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = create(admin, newPerson("Trial To Member", "9810000072", lnx.getId()));
        call(post("/api/v1/people/" + id + "/trials"), admin, map("visitDate", today().toString(), "type", "FREE")).andExpect(status().isOk());
        call(post("/api/v1/people/" + id + "/stage"), admin, map("stage", "MEMBER")).andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("MEMBER"))
                .andExpect(jsonPath("$.trials.length()").value(1));
    }

    // ---------------------------------------------------------------- transfer

    @Test
    void transferKeepsHistoryAndClearsTrainerFromOldBranch() throws Exception {
        Staff sa = superAdmin();
        Staff coach = trainer(lnx);
        Map<String, Object> m = newPerson("Transferee", "9810000081", lnx.getId());
        m.put("stage", "MEMBER");
        m.put("assignedTrainerId", coach.getId().toString());
        String id = create(sa, m);
        call(post("/api/v1/people/" + id + "/transfer"), sa, map("toLocationId", lnx.getId().toString()))
                .andExpect(status().isUnprocessableContent());
        call(post("/api/v1/people/" + id + "/transfer"), sa, map("toLocationId", mdv.getId().toString(), "reason", "Moved to Madhu Vihar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationId").value(mdv.getId().toString()))
                .andExpect(jsonPath("$.assignedTrainerId").doesNotExist())
                .andExpect(jsonPath("$.transfers.length()").value(1))
                .andExpect(jsonPath("$.transfers[0].fromLocationName").value("Laxmi Nagar"))
                .andExpect(jsonPath("$.transfers[0].toLocationName").value("Madhu Vihar"))
                .andExpect(jsonPath("$.transfers[0].reason").value("Moved to Madhu Vihar"));
        call(get("/api/v1/people?locationId=" + mdv.getId()), sa, null).andExpect(jsonPath("$.totalElements").value(1));
        call(get("/api/v1/people?locationId=" + lnx.getId()), sa, null).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void locationAdminCannotTransferWithoutPermissionOrAccessToSource() throws Exception {
        Staff sa = superAdmin();
        Staff mdvAdmin = locationAdmin(mdv);
        String id = create(sa, newPerson("Not Yours", "9810000082", lnx.getId()));
        call(post("/api/v1/people/" + id + "/transfer"), mdvAdmin, map("toLocationId", mdv.getId().toString()))
                .andExpect(status().isNotFound());
        Staff lnxAdmin = locationAdmin(lnx);
        override(lnxAdmin, Permission.MEMBER_TRANSFER, false);
        call(post("/api/v1/people/" + id + "/transfer"), lnxAdmin, map("toLocationId", mdv.getId().toString()))
                .andExpect(status().isForbidden());
        Staff coach = trainer(lnx);
        call(post("/api/v1/people/" + id + "/transfer"), coach, map("toLocationId", mdv.getId().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotTransferToAnInactiveLocation() throws Exception {
        Staff sa = superAdmin();
        String id = create(sa, newPerson("To Closed", "9810000083", lnx.getId()));
        call(post("/api/v1/locations/" + mdv.getId() + "/deactivate"), sa, null).andExpect(status().isOk());
        call(post("/api/v1/people/" + id + "/transfer"), sa, map("toLocationId", mdv.getId().toString()))
                .andExpect(status().is4xxClientError());
    }

    // -------------------------------------------------------------------- notes

    @Test
    void notesAreAddedNewestFirstWithAuthor() throws Exception {
        Staff admin = locationAdmin(lnx);
        String id = create(admin, newPerson("Noted", "9810000091", lnx.getId()));
        call(post("/api/v1/people/" + id + "/notes"), admin, map("body", "First call, no answer"))
                .andExpect(status().isCreated());
        call(post("/api/v1/people/" + id + "/notes"), admin, map("body", "Spoke, joining Monday"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.noteEntries.length()").value(2))
                .andExpect(jsonPath("$.noteEntries[0].body").value("Spoke, joining Monday"))
                .andExpect(jsonPath("$.noteEntries[0].createdBy").isNotEmpty());
        call(post("/api/v1/people/" + id + "/notes"), admin, map("body", "   ")).andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------- trainer options

    @Test
    void trainerOptionsListsActiveTrainersAtThatLocationOnly() throws Exception {
        Staff admin = locationAdmin(lnx);
        Staff t1 = trainer(lnx);
        trainer(mdv);
        Staff inactive = trainer(lnx);
        inactive.setActive(false);
        staffRepository.saveAndFlush(inactive);
        call(get("/api/v1/people/trainer-options?locationId=" + lnx.getId()), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(t1.getId().toString()));
        call(get("/api/v1/people/trainer-options?locationId=" + mdv.getId()), admin, null).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------- cross-module rules

    @Test
    void deletingATrainerClearsTheirAssignments() throws Exception {
        Staff sa = superAdmin();
        Staff coach = trainer(lnx);
        Map<String, Object> m = newPerson("Orphaned", "9810000101", lnx.getId());
        m.put("assignedTrainerId", coach.getId().toString());
        String id = create(sa, m);
        call(delete("/api/v1/staff/" + coach.getId()), sa, null).andExpect(status().is2xxSuccessful());
        call(get("/api/v1/people/" + id), sa, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedTrainerId").doesNotExist());
    }

    @Test
    void locationWithPeopleCannotBeDeleted() throws Exception {
        Staff sa = superAdmin();
        create(sa, newPerson("Anchor", "9810000102", mdv.getId()));
        call(delete("/api/v1/locations/" + mdv.getId()), sa, null).andExpect(status().isUnprocessableContent());
    }

    @Test
    void auditTrailRecordsTheLifecycle() throws Exception {
        Staff sa = superAdmin();
        String id = create(sa, newPerson("Audited", "9810000103", lnx.getId()));
        call(post("/api/v1/people/" + id + "/trials"), sa, map("visitDate", today().toString(), "type", "FREE")).andExpect(status().isOk());
        call(post("/api/v1/people/" + id + "/transfer"), sa, map("toLocationId", mdv.getId().toString())).andExpect(status().isOk());
        var actions = jdbc.queryForList("SELECT action FROM audit_log WHERE entity_type='PERSON' AND entity_id=?::uuid ORDER BY occurred_at, id", String.class, id);
        assertThat(actions).containsExactly("PERSON_CREATED", "PERSON_TRIAL_RECORDED", "PERSON_TRANSFERRED");
    }
}
