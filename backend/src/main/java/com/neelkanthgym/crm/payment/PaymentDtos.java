package com.neelkanthgym.crm.payment;

import com.neelkanthgym.crm.person.PaymentMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public enum Status { PAID, VOIDED, REVERSAL }

    public record PaymentRow(
            UUID id,
            String receiptNo,
            Instant paidAt,
            UUID personId,
            String personName,
            String personPhone,
            UUID locationId,
            String locationCode,
            PaymentType type,
            long amountPaise,
            PaymentMode mode,
            String reference,
            UUID collectedById,
            String collectedByName,
            Status status,
            String planName,
            boolean legacy,
            boolean amountKnown,
            String voidReason) {
    }

    /** Totals for everything the filters match (not just the current page). Voided money nets to zero. */
    public record Totals(long netPaise, long count, Map<PaymentMode, Long> byMode) {
    }

    public record PaymentList(List<PaymentRow> content, int page, int size, long totalElements, int totalPages, Totals totals) {
    }

    /** Everything the receipt page prints. */
    public record ReceiptDetail(
            PaymentRow payment,
            String gymName,
            String locationName,
            String locationAddress,
            String locationPhone,
            UUID membershipId,
            String planName,
            LocalDate startDate,
            LocalDate endDate,
            Long listPricePaise,
            Long discountPaise,
            String discountReason,
            Long joiningFeePaise,
            String notes,
            Instant voidedAt,
            String voidedByName,
            String voidReason,
            String reversedReceiptNo,
            String reversalReceiptNo) {
    }

    public record VoidRequest(@NotBlank @Size(min = 3, max = 300) String reason) {
    }
}
