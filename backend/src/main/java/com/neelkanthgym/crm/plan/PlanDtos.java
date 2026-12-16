package com.neelkanthgym.crm.plan;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Request/response shapes for plans and pricing. All money is integer paise (GST-inclusive). */
public final class PlanDtos {

    /** Highest price or fee accepted: Rs 1,00,000. A guard against typos (an extra zero). */
    public static final long MAX_PAISE = 10_000_000L;

    private PlanDtos() {
    }

    public record CreatePlanRequest(
            @NotBlank @Size(max = 80) String name,
            @NotNull @Min(1) @Max(60) Integer durationMonths,
            @Size(max = 500) String description,
            @Min(0) @Max(1000) Integer displayOrder) {
    }

    /** Duration is deliberately absent: it cannot change after creation. */
    public record UpdatePlanRequest(
            @NotBlank @Size(max = 80) String name,
            @Size(max = 500) String description,
            @Min(0) @Max(1000) Integer displayOrder) {
    }

    /**
     * Sets a branch's price and/or availability for a plan. Give {@code amountPaise} to set a price
     * (from {@code effectiveFrom}, default today); give {@code available} to switch it on or off.
     */
    public record SetPlanLocationRequest(
            Boolean available,
            @Min(1) @Max(MAX_PAISE) Long amountPaise,
            LocalDate effectiveFrom) {
    }

    /** Give one or both fees. A fee of 0 means "no fee". */
    public record SetFeesRequest(
            @Min(0) @Max(MAX_PAISE) Long joiningFeePaise,
            @Min(0) @Max(MAX_PAISE) Long dayPassFeePaise,
            LocalDate effectiveFrom) {
    }

    public record CopyPricingRequest(@NotNull UUID fromLocationId, @NotNull UUID toLocationId, Boolean overwrite) {
    }

    public record PriceView(long amountPaise, LocalDate effectiveFrom) {
    }

    /** One cell of the plan x branch grid. {@code offered} = sellable right now. */
    public record PlanLocationPricing(
            UUID locationId,
            String locationCode,
            String locationName,
            boolean available,
            boolean offered,
            PriceView current,
            PriceView upcoming) {
    }

    public record PlanResponse(
            UUID id,
            String name,
            int durationMonths,
            String description,
            int displayOrder,
            boolean active,
            List<PlanLocationPricing> locations,
            Instant updatedAt,
            long version) {
    }

    public record OfferedPlan(
            UUID planId,
            String name,
            int durationMonths,
            String description,
            long amountPaise,
            LocalDate effectiveFrom) {
    }

    /** What can be sold at a branch today. This is what the sales screen reads. */
    public record LocationPricingResponse(
            UUID locationId,
            LocalDate asOf,
            List<OfferedPlan> plans,
            long joiningFeePaise,
            long dayPassFeePaise) {
    }

    public record PriceHistoryItem(long amountPaise, LocalDate effectiveFrom, Instant recordedAt, UUID recordedBy) {
    }

    public record CopyPricingResult(int plansCopied, int plansSkipped, boolean feesCopied) {
    }
}
