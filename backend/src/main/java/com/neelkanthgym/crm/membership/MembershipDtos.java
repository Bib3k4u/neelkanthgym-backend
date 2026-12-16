package com.neelkanthgym.crm.membership;

import com.neelkanthgym.crm.person.PaymentMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class MembershipDtos {

    private MembershipDtos() {
    }

    /** Selling or renewing. Dates and money are worked out by the server; the client only chooses. */
    public record SellRequest(
            @NotNull UUID planId,
            /** Leave out to start the day after the current membership ends (or today). */
            LocalDate startDate,
            @Min(0) @Max(10_000_000) Long discountPaise,
            @Size(max = 300) String discountReason,
            Boolean waiveJoiningFee,
            @Size(max = 300) String joiningFeeWaiverReason,
            @NotNull PaymentMode paymentMode,
            @Size(max = 80) String paymentReference,
            /** What the screen showed as the total; if the price has changed since, the sale is refused so nobody is surprised. */
            @Min(0) Long expectedTotalPaise,
            @Size(max = 500) String notes) {
    }

    public record ExtendRequest(@NotNull @Min(1) @Max(365) Integer days, @NotBlank @Size(min = 3, max = 300) String reason) {
    }

    public enum Phase { UPCOMING, ACTIVE, EXPIRED, CANCELLED }

    public record MembershipView(
            UUID id,
            UUID planId,
            String planName,
            int durationMonths,
            LocalDate startDate,
            LocalDate endDate,
            Phase phase,
            long daysLeft,
            int extendedDays,
            boolean legacy,
            Instant createdAt,
            String cancelReason,
            /* money and receipts: hidden from people who may not see payments */
            Long listPricePaise,
            Long discountPaise,
            String discountReason,
            Long joiningFeePaise,
            Long finalPaise,
            UUID paymentId,
            String receiptNo) {
    }

    /** What a preview of a sale would cost, so the screen can show the real numbers before saving. */
    public record SaleQuote(
            UUID planId,
            String planName,
            int durationMonths,
            LocalDate startDate,
            LocalDate endDate,
            long listPricePaise,
            long joiningFeePaise,
            boolean firstMembership,
            long maxDiscountPaise,
            boolean hasCurrentMembership,
            LocalDate currentEndDate) {
    }

    public record SaleResult(MembershipView membership, UUID paymentId, String receiptNo, long totalPaise) {
    }
}
