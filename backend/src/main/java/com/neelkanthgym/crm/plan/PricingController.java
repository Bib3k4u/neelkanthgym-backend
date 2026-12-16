package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.plan.PlanDtos.CopyPricingRequest;
import com.neelkanthgym.crm.plan.PlanDtos.CopyPricingResult;
import com.neelkanthgym.crm.plan.PlanDtos.LocationPricingResponse;
import com.neelkanthgym.crm.plan.PlanDtos.SetFeesRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PricingController {

    private final PricingService pricing;

    /** What can be sold at this branch today, with its fees. */
    @GetMapping("/locations/{locationId}/pricing")
    @PreAuthorize("hasAuthority('PLAN_VIEW')")
    public LocationPricingResponse pricing(@PathVariable UUID locationId) {
        return pricing.pricingFor(locationId);
    }

    @PutMapping("/locations/{locationId}/fees")
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public LocationPricingResponse setFees(@PathVariable UUID locationId, @Valid @RequestBody SetFeesRequest request) {
        return pricing.setFees(locationId, request);
    }

    @PostMapping("/pricing/copy")
    @PreAuthorize("hasAuthority('PLAN_MANAGE')")
    public CopyPricingResult copy(@Valid @RequestBody CopyPricingRequest request) {
        return pricing.copy(request);
    }
}
