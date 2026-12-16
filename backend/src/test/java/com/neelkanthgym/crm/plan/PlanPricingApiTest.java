package com.neelkanthgym.crm.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.plan.PlanDtos.OfferedPlan;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class PlanPricingApiTest extends IntegrationTest {

    @Autowired
    PricingService pricingService;
    @Autowired
    PlanRepository planRepository;
    @Autowired
    BusinessClock clock;

    Staff sa;
    Plan monthly;
    Plan quarterly;

    @BeforeEach
    void setUp() {
        sa = superAdmin();
        monthly = planRepository.findAll().stream().filter(p -> p.getName().equals("Monthly")).findFirst().orElseThrow();
        quarterly = planRepository.findAll().stream().filter(p -> p.getName().equals("Quarterly")).findFirst().orElseThrow();
    }

    // ---------------------------------------------------------------- helpers

    private ResultActions send(Staff who, org.springframework.http.HttpMethod method, String url, Object body) throws Exception {
        var req = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(method, url)
                .header(HttpHeaders.AUTHORIZATION, bearer(who));
        if (body != null) {
            req = req.contentType(MediaType.APPLICATION_JSON).content(body(body));
        }
        return mvc.perform(req);
    }

    private ResultActions setPrice(Plan plan, com.neelkanthgym.crm.location.Location loc, Map<String, Object> body) throws Exception {
        return send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/plans/" + plan.getId() + "/locations/" + loc.getId(), body);
    }

    // ------------------------------------------------------------------ tests

    @Test
    void migrationSeedsTheFourPlanTypesAndOffersNothingYet() throws Exception {
        mvc.perform(get("/api/v1/plans").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].name").value("Monthly"))
                .andExpect(jsonPath("$[0].durationMonths").value(1))
                .andExpect(jsonPath("$[3].name").value("Yearly"))
                .andExpect(jsonPath("$[3].durationMonths").value(12))
                .andExpect(jsonPath("$[0].locations.length()").value(2))
                .andExpect(jsonPath("$[0].locations[0].offered").value(false));
        mvc.perform(get("/api/v1/locations/" + lnx.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.plans.length()").value(0))
                .andExpect(jsonPath("$.joiningFeePaise").value(0));
    }

    @Test
    void superAdminManagesTheCatalog() throws Exception {
        String created = send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/plans",
                map("name", "Couple Monthly", "durationMonths", 1, "description", "Two people", "displayOrder", 9))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durationMonths").value(1))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        String id = jsonMapper.readTree(created).get("id").asString();

        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/plans", map("name", "couple monthly", "durationMonths", 1))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_VALUE"));
        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/plans", map("name", "", "durationMonths", 0))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.length()").value(2));

        send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/plans/" + id,
                map("name", "Couple 1 Month", "description", "Updated", "durationMonths", 99))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Couple 1 Month"))
                .andExpect(jsonPath("$.durationMonths").value(1)); // duration cannot change

        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/plans/" + id + "/archive", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/v1/plans").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.length()").value(4)); // archived hidden by default
        mvc.perform(get("/api/v1/plans").param("includeInactive", "true").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.length()").value(5));
        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/plans/" + id + "/activate", null)
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void pricesDifferPerBranchAndOnlyPricedPlansAreOffered() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk())
                .andExpect(jsonPath("$.offered").value(true))
                .andExpect(jsonPath("$.current.amountPaise").value(150000))
                .andExpect(jsonPath("$.locationCode").value("LNX"));
        setPrice(monthly, mdv, map("amountPaise", 120000)).andExpect(status().isOk());
        setPrice(quarterly, lnx, map("amountPaise", 400000)).andExpect(status().isOk()); // not at MDV

        mvc.perform(get("/api/v1/locations/" + lnx.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.plans.length()").value(2))
                .andExpect(jsonPath("$.plans[0].name").value("Monthly"))
                .andExpect(jsonPath("$.plans[0].amountPaise").value(150000))
                .andExpect(jsonPath("$.plans[1].name").value("Quarterly"));
        mvc.perform(get("/api/v1/locations/" + mdv.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.plans.length()").value(1))
                .andExpect(jsonPath("$.plans[0].amountPaise").value(120000));
    }

    @Test
    void priceValidation() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 0)).andExpect(status().isBadRequest());
        setPrice(monthly, lnx, map("amountPaise", -500)).andExpect(status().isBadRequest());
        setPrice(monthly, lnx, map("amountPaise", 10_000_001)).andExpect(status().isBadRequest());
        setPrice(monthly, lnx, map()).andExpect(status().isBadRequest()); // nothing to change
        setPrice(monthly, lnx, map("available", true, "effectiveFrom", clock.today().plusDays(3).toString()))
                .andExpect(status().isBadRequest()); // a date without an amount
        setPrice(monthly, lnx, map("amountPaise", 100000, "effectiveFrom", clock.today().minusDays(1).toString()))
                .andExpect(status().isUnprocessableEntity()); // cannot rewrite the past
        setPrice(monthly, lnx, map("amountPaise", 100000, "effectiveFrom", clock.today().plusDays(400).toString()))
                .andExpect(status().isUnprocessableEntity());
        send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/plans/" + UUID.randomUUID() + "/locations/" + lnx.getId(),
                map("amountPaise", 1000)).andExpect(status().isNotFound());
    }

    @Test
    void futurePriceIsScheduledAndTakesEffectLater() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        LocalDate later = clock.today().plusDays(30);
        setPrice(monthly, lnx, map("amountPaise", 175000, "effectiveFrom", later.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.current.amountPaise").value(150000))
                .andExpect(jsonPath("$.upcoming.amountPaise").value(175000))
                .andExpect(jsonPath("$.upcoming.effectiveFrom").value(later.toString()));

        // sales today use the current price; a sale dated after the change uses the new one
        assertThat(pricingService.requireOffer(monthly.getId(), lnx.getId(), clock.today()).amountPaise()).isEqualTo(150000);
        assertThat(pricingService.requireOffer(monthly.getId(), lnx.getId(), later).amountPaise()).isEqualTo(175000);
    }

    @Test
    void sameDayEditReplacesTheValueWithoutDuplicatingHistory() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        setPrice(monthly, lnx, map("amountPaise", 155000)).andExpect(status().isOk())
                .andExpect(jsonPath("$.current.amountPaise").value(155000));
        send(sa, org.springframework.http.HttpMethod.GET, "/api/v1/plans/" + monthly.getId() + "/locations/" + lnx.getId() + "/history", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void historyKeepsEveryVersionNewestFirst() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        setPrice(monthly, lnx, map("amountPaise", 160000, "effectiveFrom", clock.today().plusDays(10).toString())).andExpect(status().isOk());
        send(sa, org.springframework.http.HttpMethod.GET, "/api/v1/plans/" + monthly.getId() + "/locations/" + lnx.getId() + "/history", null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].amountPaise").value(160000))
                .andExpect(jsonPath("$[1].amountPaise").value(150000));
    }

    @Test
    void availabilityCanBeSwitchedOffAndOn() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        setPrice(monthly, lnx, map("available", false)).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false)).andExpect(jsonPath("$.offered").value(false))
                .andExpect(jsonPath("$.current.amountPaise").value(150000)); // price kept
        mvc.perform(get("/api/v1/locations/" + lnx.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.plans.length()").value(0));
        assertThatThrownBy(() -> pricingService.requireOffer(monthly.getId(), lnx.getId(), clock.today()))
                .isInstanceOf(ApiException.class).hasMessageContaining("not offered");

        setPrice(monthly, lnx, map("available", true)).andExpect(jsonPath("$.offered").value(true));
    }

    @Test
    void cannotOfferAPlanThatHasNoPrice() throws Exception {
        setPrice(monthly, lnx, map("available", true)).andExpect(status().isUnprocessableEntity());
        Integer links = jdbc.queryForObject("SELECT count(*) FROM plan_location", Integer.class);
        assertThat(links).isZero(); // rolled back
    }

    @Test
    void archivedPlansAreNotSoldOrPriced() throws Exception {
        setPrice(quarterly, lnx, map("amountPaise", 400000)).andExpect(status().isOk());
        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/plans/" + quarterly.getId() + "/archive", null).andExpect(status().isOk());
        mvc.perform(get("/api/v1/locations/" + lnx.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.plans.length()").value(0));
        setPrice(quarterly, lnx, map("amountPaise", 410000)).andExpect(status().isUnprocessableEntity());
        assertThatThrownBy(() -> pricingService.requireOffer(quarterly.getId(), lnx.getId(), clock.today()))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void cannotPriceAnInactiveLocation() throws Exception {
        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/locations/" + mdv.getId() + "/deactivate", null).andExpect(status().isOk());
        setPrice(monthly, mdv, map("amountPaise", 100000)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void feesAreSetPerBranchAndReadWithPricing() throws Exception {
        send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/locations/" + lnx.getId() + "/fees",
                map("joiningFeePaise", 100000, "dayPassFeePaise", 30000))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joiningFeePaise").value(100000))
                .andExpect(jsonPath("$.dayPassFeePaise").value(30000));
        send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/locations/" + lnx.getId() + "/fees", map("joiningFeePaise", 0))
                .andExpect(jsonPath("$.joiningFeePaise").value(0)) // zero = no joining fee
                .andExpect(jsonPath("$.dayPassFeePaise").value(30000)); // untouched
        mvc.perform(get("/api/v1/locations/" + mdv.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.dayPassFeePaise").value(0)); // other branch unaffected

        send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/locations/" + lnx.getId() + "/fees", map())
                .andExpect(status().isBadRequest());
        send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/locations/" + lnx.getId() + "/fees", map("joiningFeePaise", -1))
                .andExpect(status().isBadRequest());
        assertThat(pricingService.feeAt(lnx.getId(), FeeType.DAY_PASS, clock.today())).isEqualTo(30000);
        assertThat(pricingService.feeAt(lnx.getId(), FeeType.JOINING, clock.today())).isZero();
    }

    @Test
    void copyPricesFromAnotherBranch() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        setPrice(quarterly, lnx, map("amountPaise", 400000)).andExpect(status().isOk());
        setPrice(monthly, mdv, map("amountPaise", 120000)).andExpect(status().isOk()); // MDV already has Monthly
        send(sa, org.springframework.http.HttpMethod.PUT, "/api/v1/locations/" + lnx.getId() + "/fees", map("joiningFeePaise", 50000)).andExpect(status().isOk());

        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/pricing/copy",
                map("fromLocationId", lnx.getId(), "toLocationId", mdv.getId(), "overwrite", false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plansCopied").value(1))
                .andExpect(jsonPath("$.plansSkipped").value(1))
                .andExpect(jsonPath("$.feesCopied").value(true));
        mvc.perform(get("/api/v1/locations/" + mdv.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.plans.length()").value(2))
                .andExpect(jsonPath("$.plans[0].amountPaise").value(120000)) // kept
                .andExpect(jsonPath("$.plans[1].amountPaise").value(400000)) // copied
                .andExpect(jsonPath("$.joiningFeePaise").value(50000));

        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/pricing/copy",
                map("fromLocationId", lnx.getId(), "toLocationId", mdv.getId(), "overwrite", true))
                .andExpect(jsonPath("$.plansCopied").value(2));
        mvc.perform(get("/api/v1/locations/" + mdv.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(sa)))
                .andExpect(jsonPath("$.plans[0].amountPaise").value(150000));

        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/pricing/copy",
                map("fromLocationId", lnx.getId(), "toLocationId", lnx.getId())).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void locationAdminSeesOnlyTheirBranchAndCannotChangeAnything() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        setPrice(monthly, mdv, map("amountPaise", 120000)).andExpect(status().isOk());
        Staff admin = locationAdmin(lnx);

        mvc.perform(get("/api/v1/plans").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].locations.length()").value(1))
                .andExpect(jsonPath("$[0].locations[0].locationCode").value("LNX"))
                .andExpect(jsonPath("$[0].locations[0].current.amountPaise").value(150000));
        mvc.perform(get("/api/v1/locations/" + lnx.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.plans.length()").value(1));
        mvc.perform(get("/api/v1/locations/" + mdv.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isForbidden());

        send(admin, org.springframework.http.HttpMethod.PUT, "/api/v1/plans/" + monthly.getId() + "/locations/" + lnx.getId(), map("amountPaise", 1000))
                .andExpect(status().isForbidden());
        send(admin, org.springframework.http.HttpMethod.POST, "/api/v1/plans", map("name", "X", "durationMonths", 1)).andExpect(status().isForbidden());
        send(admin, org.springframework.http.HttpMethod.PUT, "/api/v1/locations/" + lnx.getId() + "/fees", map("joiningFeePaise", 1)).andExpect(status().isForbidden());
        send(admin, org.springframework.http.HttpMethod.POST, "/api/v1/pricing/copy",
                map("fromLocationId", lnx.getId(), "toLocationId", mdv.getId())).andExpect(status().isForbidden());
        send(admin, org.springframework.http.HttpMethod.GET, "/api/v1/plans/" + monthly.getId() + "/locations/" + lnx.getId() + "/history", null)
                .andExpect(status().isForbidden());
    }

    @Test
    void locationAdminCannotSeeArchivedPlans() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        send(sa, org.springframework.http.HttpMethod.POST, "/api/v1/plans/" + monthly.getId() + "/archive", null).andExpect(status().isOk());
        Staff admin = locationAdmin(lnx);
        mvc.perform(get("/api/v1/plans").param("includeInactive", "true").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/v1/plans/" + monthly.getId()).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void trainerHasNoAccessToPricing() throws Exception {
        Staff t = trainer(lnx);
        mvc.perform(get("/api/v1/plans").header(HttpHeaders.AUTHORIZATION, bearer(t))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/locations/" + lnx.getId() + "/pricing").header(HttpHeaders.AUTHORIZATION, bearer(t)))
                .andExpect(status().isForbidden());
    }

    @Test
    void pricingChangesAreAudited() throws Exception {
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        setPrice(monthly, lnx, map("amountPaise", 160000)).andExpect(status().isOk());
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT before_state::text AS b, after_state::text AS a, actor_id FROM audit_log WHERE action = 'PLAN_PRICING_SET' ORDER BY occurred_at DESC LIMIT 1");
        assertThat((String) row.get("b")).contains("150000");
        assertThat((String) row.get("a")).contains("160000");
        assertThat(row.get("actor_id")).isEqualTo(sa.getId());
    }

    @Test
    void requireOfferLookupForSales() throws Exception {
        assertThatThrownBy(() -> pricingService.requireOffer(monthly.getId(), lnx.getId(), clock.today()))
                .isInstanceOf(ApiException.class); // nothing priced yet
        setPrice(monthly, lnx, map("amountPaise", 150000)).andExpect(status().isOk());
        OfferedPlan offer = pricingService.requireOffer(monthly.getId(), lnx.getId(), clock.today());
        assertThat(offer.name()).isEqualTo("Monthly");
        assertThat(offer.durationMonths()).isEqualTo(1);
        assertThat(offer.amountPaise()).isEqualTo(150000);
        assertThatThrownBy(() -> pricingService.requireOffer(monthly.getId(), mdv.getId(), clock.today()))
                .isInstanceOf(ApiException.class).hasMessageContaining("not offered");
    }
}
