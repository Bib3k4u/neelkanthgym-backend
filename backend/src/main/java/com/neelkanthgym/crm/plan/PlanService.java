package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.location.LocationDtos.LocationResponse;
import com.neelkanthgym.crm.location.LocationService;
import com.neelkanthgym.crm.plan.PlanDtos.CreatePlanRequest;
import com.neelkanthgym.crm.plan.PlanDtos.PlanLocationPricing;
import com.neelkanthgym.crm.plan.PlanDtos.PlanResponse;
import com.neelkanthgym.crm.plan.PlanDtos.UpdatePlanRequest;
import com.neelkanthgym.crm.security.AccessPolicy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The plan catalog. Writes are SuperAdmin only (enforced on the controller). */
@Service
@RequiredArgsConstructor
public class PlanService {

    private static final String ENTITY = "PLAN";

    private final PlanRepository repository;
    private final PricingService pricing;
    private final LocationService locations;
    private final AccessPolicy access;
    private final AuditService audit;

    @Transactional
    public PlanResponse create(CreatePlanRequest req) {
        String name = req.name().trim();
        if (repository.existsByNameIgnoreCase(name)) {
            throw ApiException.duplicate("A plan with this name already exists");
        }
        Plan plan = new Plan();
        plan.setName(name);
        plan.setDurationMonths(req.durationMonths());
        plan.setDescription(blankToNull(req.description()));
        plan.setDisplayOrder(req.displayOrder() == null ? 0 : req.displayOrder());
        repository.saveAndFlush(plan);
        audit.record("PLAN_CREATED", ENTITY, plan.getId(), null, null, snapshot(plan));
        return toResponse(plan);
    }

    @Transactional
    public PlanResponse update(UUID id, UpdatePlanRequest req) {
        Plan plan = find(id);
        String name = req.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw ApiException.duplicate("A plan with this name already exists");
        }
        Map<String, Object> before = snapshot(plan);
        plan.setName(name);
        plan.setDescription(blankToNull(req.description()));
        if (req.displayOrder() != null) {
            plan.setDisplayOrder(req.displayOrder());
        }
        repository.saveAndFlush(plan);
        audit.record("PLAN_UPDATED", ENTITY, id, null, before, snapshot(plan));
        return toResponse(plan);
    }

    @Transactional
    public PlanResponse setActive(UUID id, boolean active) {
        Plan plan = find(id);
        if (plan.isActive() != active) {
            Map<String, Object> before = snapshot(plan);
            plan.setActive(active);
            repository.saveAndFlush(plan);
            audit.record(active ? "PLAN_ACTIVATED" : "PLAN_ARCHIVED", ENTITY, id, null, before, snapshot(plan));
        }
        return toResponse(plan);
    }

    @Transactional(readOnly = true)
    public PlanResponse get(UUID id) {
        Plan plan = find(id);
        if (!plan.isActive() && !access.isUnrestricted()) {
            throw ApiException.notFound("Plan");
        }
        return toResponse(plan);
    }

    /**
     * The catalog with each plan's price at every branch the caller may see. Only SuperAdmin can
     * list archived plans.
     */
    @Transactional(readOnly = true)
    public List<PlanResponse> list(boolean includeInactive) {
        boolean withArchived = includeInactive && access.isUnrestricted();
        List<Plan> plans = withArchived
                ? repository.findAllByOrderByDisplayOrderAscNameAsc()
                : repository.findAllByActiveTrueOrderByDisplayOrderAscNameAsc();
        Map<UUID, List<PlanLocationPricing>> grid = pricing.grid(plans, visibleLocations());
        return plans.stream().map(p -> response(p, grid.getOrDefault(p.getId(), List.of()))).toList();
    }

    // ---------------------------------------------------------------- helpers

    private PlanResponse toResponse(Plan plan) {
        return response(plan, pricing.grid(List.of(plan), visibleLocations()).get(plan.getId()));
    }

    private List<LocationResponse> visibleLocations() {
        return locations.list().stream().filter(LocationResponse::active).toList();
    }

    private static PlanResponse response(Plan p, List<PlanLocationPricing> cells) {
        return new PlanResponse(p.getId(), p.getName(), p.getDurationMonths(), p.getDescription(),
                p.getDisplayOrder(), p.isActive(), cells, p.getUpdatedAt(), p.getVersion());
    }

    private Plan find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Plan"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Map<String, Object> snapshot(Plan p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", p.getName());
        m.put("durationMonths", p.getDurationMonths());
        m.put("description", p.getDescription());
        m.put("displayOrder", p.getDisplayOrder());
        m.put("active", p.isActive());
        return m;
    }
}
