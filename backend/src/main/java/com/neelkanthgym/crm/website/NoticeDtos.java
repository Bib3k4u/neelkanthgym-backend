package com.neelkanthgym.crm.website;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class NoticeDtos {

    private NoticeDtos() {
    }

    /** Create or replace a notice. {@code locationId} null = every branch. */
    public record NoticeRequest(
            @NotBlank @Size(max = 120) String title,
            @NotBlank @Size(max = 1000) String body,
            @NotNull NoticeKind kind,
            @NotNull LocalDate startsOn,
            LocalDate endsOn,
            UUID locationId,
            Boolean published) {
    }

    public record NoticeResponse(
            UUID id,
            String title,
            String body,
            NoticeKind kind,
            LocalDate startsOn,
            LocalDate endsOn,
            UUID locationId,
            boolean published,
            NoticeStatus status,
            Instant publishedAt,
            boolean editable,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }

    public record PublicNotice(UUID id, String title, String body, NoticeKind kind, LocalDate startsOn,
            LocalDate endsOn, String location) {
    }
}
