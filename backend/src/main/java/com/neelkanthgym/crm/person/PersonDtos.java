package com.neelkanthgym.crm.person;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class PersonDtos {

    private static final String HTTPS = "^https://\\S+$";

    private PersonDtos() {
    }

    /** Name and phone are the only required details; everything else can be filled in later. */
    public record CreatePersonRequest(
            @NotBlank @Size(max = 50) String fullName,
            @NotBlank @Size(max = 20) String phone,
            @Email @Size(max = 254) String email,
            Gender gender,
            @Past LocalDate dateOfBirth,
            @Size(max = 300) String address,
            @Size(max = 120) String emergencyContactName,
            @Size(max = 20) String emergencyContactPhone,
            @Size(max = 500) @Pattern(regexp = HTTPS, message = "Must be an https URL") String photoUrl,
            @NotNull UUID locationId,
            /** LEAD (default) or MEMBER. A trial is recorded as a visit, never chosen here. */
            PersonStage stage,
            LeadSource source,
            @Size(max = 120) String partnerName,
            UUID assignedTrainerId,
            Boolean whatsappConsent,
            @Size(max = 2000) String notes,
            LocalDate followUpDate) {
    }

    /** Replaces the editable details. Stage and location change through their own actions. */
    public record UpdatePersonRequest(
            @NotBlank @Size(max = 50) String fullName,
            @NotBlank @Size(max = 20) String phone,
            @Email @Size(max = 254) String email,
            Gender gender,
            @Past LocalDate dateOfBirth,
            @Size(max = 300) String address,
            @Size(max = 120) String emergencyContactName,
            @Size(max = 20) String emergencyContactPhone,
            @Size(max = 500) @Pattern(regexp = HTTPS, message = "Must be an https URL") String photoUrl,
            LeadSource source,
            @Size(max = 120) String partnerName,
            UUID assignedTrainerId,
            @NotNull Boolean whatsappConsent,
            @Size(max = 2000) String notes) {
    }

    public record FollowUpRequest(@NotNull FollowUpStatus status, LocalDate date) {
    }

    public record TrialRequest(
            @NotNull LocalDate visitDate,
            @NotNull TrialType type,
            /** Day pass only. Left out, it defaults to the location's current day-pass fee. */
            @Min(0) @Max(10_000_000) Long feePaise,
            PaymentMode paymentMode,
            @Size(max = 500) String notes) {
    }

    public record TransferRequest(@NotNull UUID toLocationId, @Size(max = 300) String reason) {
    }

    public record StageRequest(@NotNull PersonStage stage) {
    }

    public record NoteRequest(@NotBlank @Size(max = 2000) String body) {
    }

    // ------------------------------------------------------------------ responses

    public record PersonSummary(
            UUID id,
            String fullName,
            String phone,
            PersonStage stage,
            UUID locationId,
            LeadSource source,
            UUID assignedTrainerId,
            String trainerName,
            FollowUpStatus followUpStatus,
            LocalDate followUpDate,
            LocalDate joinedOn,
            Instant createdAt,
            LocalDate paidUntil,
            String planName,
            MembershipStanding standing,
            Long daysLeft) {
    }

    public record TrialView(UUID id, LocalDate visitDate, TrialType type, long feePaise, PaymentMode paymentMode,
            String notes, UUID locationId, String recordedBy, Instant createdAt) {
    }

    public record TransferView(UUID id, UUID fromLocationId, String fromLocationName, UUID toLocationId,
            String toLocationName, String reason, Instant transferredAt, String transferredBy) {
    }

    public record NoteView(UUID id, String body, Instant createdAt, String createdBy) {
    }

    public record PersonDetail(
            UUID id,
            String fullName,
            String phone,
            String email,
            Gender gender,
            LocalDate dateOfBirth,
            String address,
            String emergencyContactName,
            String emergencyContactPhone,
            String photoUrl,
            UUID locationId,
            PersonStage stage,
            LeadSource source,
            String partnerName,
            UUID assignedTrainerId,
            String trainerName,
            boolean whatsappConsent,
            String notes,
            LocalDate joinedOn,
            FollowUpStatus followUpStatus,
            LocalDate followUpDate,
            LocalDate paidUntil,
            String planName,
            MembershipStanding standing,
            Long daysLeft,
            Instant createdAt,
            Instant updatedAt,
            long version,
            List<TrialView> trials,
            List<TransferView> transfers,
            List<NoteView> noteEntries) {
    }

    /** Answer to "does this phone number already belong to someone?". The person is only included if the caller may see them. */
    public record PhoneLookup(boolean exists, PersonSummary person) {
    }
}
