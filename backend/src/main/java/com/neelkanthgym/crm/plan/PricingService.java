package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.error.ErrorCode;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.location.LocationDtos.LocationResponse;
import com.neelkanthgym.crm.location.LocationService;
import com.neelkanthgym.crm.plan.PlanDtos.CopyPricingRequest;
import com.neelkanthgym.crm.plan.PlanDtos.CopyPricingResult;
import com.neelkanthgym.crm.plan.PlanDtos.LocationPricingResponse;
import com.neelkanthgym.crm.plan.PlanDtos.OfferedPlan;
import com.neelkanthgym.crm.plan.PlanDtos.PlanLocationPricing;
import com.neelkanthgym.crm.plan.PlanDtos.PriceHistoryItem;
import com.neelkanthgym.crm.plan.PlanDtos.PriceView;
import com.neelkanthgym.crm.plan.PlanDtos.SetFeesRequest;
import com.neelkanthgym.crm.plan.PlanDtos.SetPlanLocationRequest;
import com.neelkanthgym.crm.security.AccessPolicy;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Per-branch prices, availability and fees, plus the lookups the sales flow (CP7) relies on.
 * Prices are append-only versions: a change adds a row effective from a date, never edits the past.
 */
@Service
@RequiredArgsConstructor
public class PricingService {

    private static final int MAX_DAYS_AHEAD = 365;

    private final PlanRepository plans;
    private final PlanLocationRepository planLocations;
    private final PlanPriceRepository prices;
    private final LocationFeeRepository fees;
    private final LocationService locations;
    private final AccessPolicy access;
    private final AuditService audit;
    private final BusinessClock clock;

    // ================================================================ admin writes

    @Transactional
    public PlanLocationPricing setPlanLocation(UUID planId, UUID locationId, SetPlanLocationRequest req) {
        Plan plan = plans.findById(planId).orElseThrow(() -> ApiException.notFound("Plan"));
        if (!plan.isActive()) {
            throw ApiException.rule("Activate the plan before changing its prices");
        }
        locations.requireActiveLocations(Set.of(locationId));
        if (req.available() == null && req.amountPaise() == null) {
            throw ApiException.badRequest(ErrorCode.VALIDATION_FAILED, "Provide a price and/or availability");
        }
        if (req.amountPaise() == null && req.effectiveFrom() != null) {
            throw ApiException.badRequest(ErrorCode.VALIDATION_FAILED, "effectiveFrom needs an amountPaise");
        }
        LocalDate today = clock.today();
        LocationResponse location = locations.get(locationId);
        PlanLocation link = planLocations.findByPlanIdAndLocationId(planId, locationId).orElse(null);
        Map<String, Object> before = cellSnapshot(link, loadPrices(planId, locationId), today);

        if (req.amountPaise() != null) {
            LocalDate effective = req.effectiveFrom() == null ? today : req.effectiveFrom();
            assertEffectiveDate(effective, today);
            upsertPrice(planId, locationId, req.amountPaise(), effective);
        }
        if (link == null) {
            link = new PlanLocation();
            link.setPlanId(planId);
            link.setLocationId(locationId);
            link.setAvailable(req.available() == null || req.available());
        } else if (req.available() != null) {
            link.setAvailable(req.available());
        }
        planLocations.saveAndFlush(link);
        if (link.isAvailable() && !prices.existsByPlanIdAndLocationId(planId, locationId)) {
            throw ApiException.rule("Set a price before offering this plan at this location");
        }

        List<PlanPrice> after = loadPrices(planId, locationId);
        audit.record("PLAN_PRICING_SET", "PLAN", planId, locationId, before, cellSnapshot(link, after, today));
        return cell(plan, location, link, after, today);
    }

    @Transactional
    public LocationPricingResponse setFees(UUID locationId, SetFeesRequest req) {
        if (req.joiningFeePaise() == null && req.dayPassFeePaise() == null) {
            throw ApiException.badRequest(ErrorCode.VALIDATION_FAILED, "Provide a joining fee and/or a day pass fee");
        }
        locations.requireActiveLocations(Set.of(locationId));
        LocalDate today = clock.today();
        LocalDate effective = req.effectiveFrom() == null ? today : req.effectiveFrom();
        assertEffectiveDate(effective, today);

        Map<String, Object> before = feeSnapshot(currentFees(fees.findAllByLocationId(locationId), today));
        if (req.joiningFeePaise() != null) {
            upsertFee(locationId, FeeType.JOINING, req.joiningFeePaise(), effective);
        }
        if (req.dayPassFeePaise() != null) {
            upsertFee(locationId, FeeType.DAY_PASS, req.dayPassFeePaise(), effective);
        }
        fees.flush();
        Map<String, Object> after = feeSnapshot(currentFees(fees.findAllByLocationId(locationId), today));
        after.put("effectiveFrom", effective.toString());
        audit.record("LOCATION_FEES_SET", "LOCATION", locationId, locationId, before, after);
        return pricingFor(locationId);
    }

    /** "Copy prices from another branch": a quick start for a branch with similar prices. */
    @Transactional
    public CopyPricingResult copy(CopyPricingRequest req) {
        UUID from = req.fromLocationId();
        UUID to = req.toLocationId();
        boolean overwrite = Boolean.TRUE.equals(req.overwrite());
        if (from.equals(to)) {
            throw ApiException.rule("Choose two different locations");
        }
        locations.requireActiveLocations(Set.of(from, to));
        LocalDate today = clock.today();

        Map<UUID, PlanLocation> fromLinks = byPlan(planLocations.findAllByLocationId(from));
        Map<UUID, List<PlanPrice>> fromPrices = groupByPlan(prices.findAllByLocationId(from));
        Map<UUID, List<PlanPrice>> toPrices = groupByPlan(prices.findAllByLocationId(to));

        int copied = 0;
        int skipped = 0;
        for (Plan plan : plans.findAllByActiveTrueOrderByDisplayOrderAscNameAsc()) {
            PlanLocation link = fromLinks.get(plan.getId());
            PriceView source = link != null && link.isAvailable()
                    ? current(fromPrices.getOrDefault(plan.getId(), List.of()), today) : null;
            if (source == null) {
                continue;
            }
            if (toPrices.containsKey(plan.getId()) && !overwrite) {
                skipped++;
                continue;
            }
            upsertPrice(plan.getId(), to, source.amountPaise(), today);
            PlanLocation target = planLocations.findByPlanIdAndLocationId(plan.getId(), to).orElseGet(() -> {
                PlanLocation l = new PlanLocation();
                l.setPlanId(plan.getId());
                l.setLocationId(to);
                return l;
            });
            target.setAvailable(true);
            planLocations.save(target);
            copied++;
        }

        List<LocationFee> fromFeeRows = fees.findAllByLocationId(from);
        boolean feesCopied = false;
        if (!fromFeeRows.isEmpty() && (fees.findAllByLocationId(to).isEmpty() || overwrite)) {
            Map<FeeType, Long> source = currentFees(fromFeeRows, today);
            source.forEach((type, amount) -> upsertFee(to, type, amount, today));
            feesCopied = true;
        }
        audit.record("PRICING_COPIED", "LOCATION", to, to, Map.of("fromLocationId", from.toString()),
                Map.of("plansCopied", copied, "plansSkipped", skipped, "feesCopied", feesCopied,
                        "overwrite", overwrite));
        return new CopyPricingResult(copied, skipped, feesCopied);
    }

    @Transactional(readOnly = true)
    public List<PriceHistoryItem> history(UUID planId, UUID locationId) {
        if (!plans.existsById(planId)) {
            throw ApiException.notFound("Plan");
        }
        return prices.findAllByPlanIdAndLocationIdOrderByEffectiveFromDesc(planId, locationId).stream()
                .map(p -> new PriceHistoryItem(p.getAmountPaise(), p.getEffectiveFrom(), p.getCreatedAt(), p.getCreatedBy()))
                .toList();
    }

    // ===================================================================== reads

    /** Everything sellable at a branch today, plus its fees. The sales screen reads this. */
    @Transactional(readOnly = true)
    public LocationPricingResponse pricingFor(UUID locationId) {
        access.requireLocation(locationId);
        LocalDate today = clock.today();
        Map<UUID, PlanLocation> links = byPlan(planLocations.findAllByLocationId(locationId));
        Map<UUID, List<PlanPrice>> priceRows = groupByPlan(prices.findAllByLocationId(locationId));

        List<OfferedPlan> offered = new ArrayList<>();
        for (Plan plan : plans.findAllByActiveTrueOrderByDisplayOrderAscNameAsc()) {
            PlanLocation link = links.get(plan.getId());
            if (link == null || !link.isAvailable()) {
                continue;
            }
            PriceView price = current(priceRows.getOrDefault(plan.getId(), List.of()), today);
            if (price != null) {
                offered.add(new OfferedPlan(plan.getId(), plan.getName(), plan.getDurationMonths(),
                        plan.getDescription(), price.amountPaise(), price.effectiveFrom()));
            }
        }
        Map<FeeType, Long> fee = currentFees(fees.findAllByLocationId(locationId), today);
        return new LocationPricingResponse(locationId, today, offered, fee.get(FeeType.JOINING),
                fee.get(FeeType.DAY_PASS));
    }

    /** Builds the plan x branch grid for the given plans and branches in a handful of queries. */
    @Transactional(readOnly = true)
    public Map<UUID, List<PlanLocationPricing>> grid(List<Plan> planList, List<LocationResponse> locationList) {
        Map<UUID, List<PlanLocationPricing>> result = new LinkedHashMap<>();
        planList.forEach(p -> result.put(p.getId(), new ArrayList<>()));
        if (planList.isEmpty() || locationList.isEmpty()) {
            return result;
        }
        List<UUID> planIds = planList.stream().map(Plan::getId).toList();
        List<UUID> locationIds = locationList.stream().map(LocationResponse::id).toList();
        Map<String, PlanLocation> links = new HashMap<>();
        planLocations.findAllByPlanIdIn(planIds).forEach(l -> links.put(key(l.getPlanId(), l.getLocationId()), l));
        Map<String, List<PlanPrice>> priceRows = new HashMap<>();
        prices.findAllByPlanIdInAndLocationIdIn(planIds, locationIds).forEach(p ->
                priceRows.computeIfAbsent(key(p.getPlanId(), p.getLocationId()), k -> new ArrayList<>()).add(p));
        LocalDate today = clock.today();
        for (Plan plan : planList) {
            for (LocationResponse loc : locationList) {
                String k = key(plan.getId(), loc.id());
                List<PlanPrice> rows = priceRows.getOrDefault(k, List.of());
                result.get(plan.getId()).add(cell(plan, loc, links.get(k), sortedAsc(rows), today));
            }
        }
        return result;
    }

    // ======================================= lookups for sales (used from CP7)

    /** The plan as sellable at a branch on a date, or a clear business-rule error. */
    @Transactional(readOnly = true)
    public OfferedPlan requireOffer(UUID planId, UUID locationId, LocalDate date) {
        Plan plan = plans.findById(planId).orElseThrow(() -> ApiException.notFound("Plan"));
        if (!plan.isActive()) {
            throw ApiException.rule("This plan is no longer offered");
        }
        PlanLocation link = planLocations.findByPlanIdAndLocationId(planId, locationId).orElse(null);
        if (link == null || !link.isAvailable()) {
            throw ApiException.rule("This plan is not offered at this location");
        }
        PriceView price = current(loadPrices(planId, locationId), date);
        if (price == null) {
            throw ApiException.rule("This plan has no price at this location yet");
        }
        return new OfferedPlan(plan.getId(), plan.getName(), plan.getDurationMonths(), plan.getDescription(),
                price.amountPaise(), price.effectiveFrom());
    }

    public record PlanInfo(UUID id, String name, int durationMonths) {
    }

    /** Active plans, for matching typed or pasted plan names (bulk import). */
    @Transactional(readOnly = true)
    public List<PlanInfo> activePlans() {
        return plans.findAllByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
                .map(p -> new PlanInfo(p.getId(), p.getName(), p.getDurationMonths())).toList();
    }

    /**
     * The branch's price for a plan around a date, for imported history: the price in force then, otherwise the
     * earliest known price. Empty when the plan was never priced at that branch.
     */
    @Transactional(readOnly = true)
    public java.util.OptionalLong historicPrice(UUID planId, UUID locationId, LocalDate date) {
        List<PlanPrice> all = loadPrices(planId, locationId);
        PriceView atDate = current(all, date);
        if (atDate != null) {
            return java.util.OptionalLong.of(atDate.amountPaise());
        }
        return all.stream().min(Comparator.comparing(PlanPrice::getEffectiveFrom))
                .map(p -> java.util.OptionalLong.of(p.getAmountPaise())).orElse(java.util.OptionalLong.empty());
    }

    /** Fee in force on a date (0 when none has been set). */
    @Transactional(readOnly = true)
    public long feeAt(UUID locationId, FeeType type, LocalDate date) {
        return currentFees(fees.findAllByLocationId(locationId), date).get(type);
    }

    // ================================================================== helpers

    private void upsertPrice(UUID planId, UUID locationId, long amountPaise, LocalDate effective) {
        PlanPrice row = prices.findByPlanIdAndLocationIdAndEffectiveFrom(planId, locationId, effective)
                .orElseGet(() -> {
                    PlanPrice p = new PlanPrice();
                    p.setPlanId(planId);
                    p.setLocationId(locationId);
                    p.setEffectiveFrom(effective);
                    return p;
                });
        row.setAmountPaise(amountPaise);
        prices.saveAndFlush(row);
    }

    private void upsertFee(UUID locationId, FeeType type, long amountPaise, LocalDate effective) {
        LocationFee row = fees.findByLocationIdAndFeeTypeAndEffectiveFrom(locationId, type, effective)
                .orElseGet(() -> {
                    LocationFee f = new LocationFee();
                    f.setLocationId(locationId);
                    f.setFeeType(type);
                    f.setEffectiveFrom(effective);
                    return f;
                });
        row.setAmountPaise(amountPaise);
        fees.save(row);
    }

    private static void assertEffectiveDate(LocalDate effective, LocalDate today) {
        if (effective.isBefore(today)) {
            throw ApiException.rule("A price or fee cannot start in the past");
        }
        if (effective.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw ApiException.rule("A price or fee can be scheduled at most one year ahead");
        }
    }

    private List<PlanPrice> loadPrices(UUID planId, UUID locationId) {
        return sortedAsc(prices.findAllByPlanIdAndLocationIdOrderByEffectiveFromDesc(planId, locationId));
    }

    private static List<PlanPrice> sortedAsc(Collection<PlanPrice> rows) {
        return rows.stream().sorted(Comparator.comparing(PlanPrice::getEffectiveFrom)).toList();
    }

    /** Latest version already in force on {@code date}, or null if none yet. */
    static PriceView current(List<PlanPrice> rows, LocalDate date) {
        PlanPrice best = null;
        for (PlanPrice p : rows) {
            if (!p.getEffectiveFrom().isAfter(date) && (best == null || p.getEffectiveFrom().isAfter(best.getEffectiveFrom()))) {
                best = p;
            }
        }
        return best == null ? null : new PriceView(best.getAmountPaise(), best.getEffectiveFrom());
    }

    /** Earliest scheduled version that has not started yet, or null. */
    static PriceView upcoming(List<PlanPrice> rows, LocalDate date) {
        PlanPrice next = null;
        for (PlanPrice p : rows) {
            if (p.getEffectiveFrom().isAfter(date) && (next == null || p.getEffectiveFrom().isBefore(next.getEffectiveFrom()))) {
                next = p;
            }
        }
        return next == null ? null : new PriceView(next.getAmountPaise(), next.getEffectiveFrom());
    }

    private static Map<FeeType, Long> currentFees(List<LocationFee> rows, LocalDate date) {
        Map<FeeType, Long> result = new EnumMap<>(FeeType.class);
        Map<FeeType, LocalDate> since = new EnumMap<>(FeeType.class);
        for (FeeType t : FeeType.values()) {
            result.put(t, 0L);
        }
        for (LocationFee f : rows) {
            LocalDate seen = since.get(f.getFeeType());
            if (!f.getEffectiveFrom().isAfter(date) && (seen == null || f.getEffectiveFrom().isAfter(seen))) {
                since.put(f.getFeeType(), f.getEffectiveFrom());
                result.put(f.getFeeType(), f.getAmountPaise());
            }
        }
        return result;
    }

    private static PlanLocationPricing cell(Plan plan, LocationResponse loc, PlanLocation link,
            List<PlanPrice> ascRows, LocalDate today) {
        boolean available = link != null && link.isAvailable();
        PriceView current = current(ascRows, today);
        return new PlanLocationPricing(loc.id(), loc.code(), loc.name(), available,
                plan.isActive() && available && current != null, current, upcoming(ascRows, today));
    }

    private static Map<String, Object> cellSnapshot(PlanLocation link, List<PlanPrice> rows, LocalDate today) {
        PriceView cur = current(rows, today);
        PriceView up = upcoming(rows, today);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("available", link != null && link.isAvailable());
        m.put("currentPaise", cur == null ? null : cur.amountPaise());
        m.put("upcomingPaise", up == null ? null : up.amountPaise());
        m.put("upcomingFrom", up == null ? null : up.effectiveFrom().toString());
        return m;
    }

    private static Map<String, Object> feeSnapshot(Map<FeeType, Long> fee) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("joiningFeePaise", fee.get(FeeType.JOINING));
        m.put("dayPassFeePaise", fee.get(FeeType.DAY_PASS));
        return m;
    }

    private static Map<UUID, PlanLocation> byPlan(List<PlanLocation> rows) {
        Map<UUID, PlanLocation> m = new HashMap<>();
        rows.forEach(r -> m.put(r.getPlanId(), r));
        return m;
    }

    private static Map<UUID, List<PlanPrice>> groupByPlan(List<PlanPrice> rows) {
        Map<UUID, List<PlanPrice>> m = new HashMap<>();
        rows.forEach(r -> m.computeIfAbsent(r.getPlanId(), k -> new ArrayList<>()).add(r));
        return m;
    }

    private static String key(UUID planId, UUID locationId) {
        return planId + "|" + locationId;
    }
}
