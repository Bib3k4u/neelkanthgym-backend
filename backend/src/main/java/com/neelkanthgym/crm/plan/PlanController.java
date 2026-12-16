package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.plan.PlanDtos.CreatePlanRequest;
import com.neelkanthgym.crm.plan.PlanDtos.PlanLocationPricing;
import com.neelkanthgym.crm.plan.PlanDtos.PlanResponse;
import com.neelkanthgym.crm.plan.PlanDtos.PriceHistoryItem;
import com.neelkanthgym.crm.plan.PlanDtos.SetPlanLocationRequest;
import com.neelkanthgym.crm.plan.PlanDtos.UpdatePlanRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/plans")
@RequiredArgsConstructor
public class PlanController {

    private final PlanService plans;
    private final PricingService pricing;

    @GetMapping
    @PreAuthorize("hasAuthority('PLAN_VIEW')")
    public List<PlanResponse> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return plans.list(includeInactive);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PLAN_VIEW')")
    public PlanResponse get(@PathVariable UUID id) {
        return plans.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public PlanResponse create(@Valid @RequestBody CreatePlanRequest request) {
        return plans.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public PlanResponse update(@PathVariable UUID id, @Valid @RequestBody UpdatePlanRequest request) {
        return plans.update(id, request);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public PlanResponse activate(@PathVariable UUID id) {
        return plans.setActive(id, true);
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public PlanResponse archive(@PathVariable UUID id) {
        return plans.setActive(id, false);
    }

    /** Set a branch's price and/or availability for this plan. */
    @PutMapping("/{planId}/locations/{locationId}")
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public PlanLocationPricing setForLocation(@PathVariable UUID planId, @PathVariable UUID locationId,
            @Valid @RequestBody SetPlanLocationRequest request) {
        return pricing.setPlanLocation(planId, locationId, request);
    }

    @GetMapping("/{planId}/locations/{locationId}/history")
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public List<PriceHistoryItem> history(@PathVariable UUID planId, @PathVariable UUID locationId) {
        return pricing.history(planId, locationId);
    }
}
