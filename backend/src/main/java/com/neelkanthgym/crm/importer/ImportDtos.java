package com.neelkanthgym.crm.importer;

import com.neelkanthgym.crm.person.PaymentMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ImportDtos {

    public static final int MAX_ROWS = 500;

    private ImportDtos() {
    }

    /** One typed or pasted line. Everything is text so a bad cell becomes a row error, not a failed request. */
    public record RowInput(
            @Size(max = 200) String name,
            @Size(max = 40) String phone,
            @Size(max = 80) String plan,
            @Size(max = 30) String startDate,
            @Size(max = 120) String collectedBy,
            @Size(max = 30) String paymentMode,
            @Size(max = 20) String amount) {
    }

    public record ImportRequest(
            @NotNull UUID locationId,
            @NotEmpty @Size(max = MAX_ROWS) List<@Valid @NotNull RowInput> rows,
            /** Commit only: import the good rows and leave the rest out. */
            Boolean skipInvalid) {
    }

    public enum RowStatus { OK, ERROR }

    public record RowResult(
            int row,
            RowStatus status,
            List<String> errors,
            String fullName,
            String phone,
            UUID planId,
            String planName,
            LocalDate startDate,
            LocalDate endDate,
            Long amountPaise,
            boolean amountGiven,
            PaymentMode mode,
            UUID collectedById,
            String collectedByName) {
    }

    public record DryRunResult(List<RowResult> rows, int okCount, int errorCount) {
    }

    public record CommitResult(UUID batchId, int imported, int skipped, List<RowResult> rows) {
    }

    public record BatchView(
            UUID id,
            UUID locationId,
            String locationCode,
            int rowsTotal,
            int rowsImported,
            int rowsSkipped,
            String status,
            Instant createdAt,
            String createdBy,
            Instant rolledBackAt) {
    }
}
