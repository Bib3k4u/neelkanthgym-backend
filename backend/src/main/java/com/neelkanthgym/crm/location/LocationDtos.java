package com.neelkanthgym.crm.location;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class LocationDtos {

    private LocationDtos() {
    }

    public record CreateLocationRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9]{2,8}$", message = "Code must be 2-8 letters or digits") String code,
            @NotBlank @Size(max = 300) String addressLine,
            @Size(max = 80) String country,
            @Size(max = 80) String city,
            @Size(max = 80) String state,
            @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9 -]{1,8}[A-Za-z0-9]$", message = "Enter a valid postal code") String pincode,
            @Size(max = 20) String phone,
            @Size(max = 20) String whatsappNumber,
            @Email @Size(max = 254) String email,
            @Size(max = 500) @Pattern(regexp = "^https://\\S+$", message = "Must be an https URL") String mapLink,
            @Size(max = 500) @Pattern(regexp = "^https://\\S+$", message = "Must be an https URL") String mapEmbedUrl) {
    }

    /** The code is immutable (it appears on receipts), so it is not part of an update. */
    public record UpdateLocationRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 300) String addressLine,
            @Size(max = 80) String country,
            @Size(max = 80) String city,
            @Size(max = 80) String state,
            @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9 -]{1,8}[A-Za-z0-9]$", message = "Enter a valid postal code") String pincode,
            @Size(max = 20) String phone,
            @Size(max = 20) String whatsappNumber,
            @Email @Size(max = 254) String email,
            @Size(max = 500) @Pattern(regexp = "^https://\\S+$", message = "Must be an https URL") String mapLink,
            @Size(max = 500) @Pattern(regexp = "^https://\\S+$", message = "Must be an https URL") String mapEmbedUrl) {
    }

    public record LocationResponse(
            UUID id,
            String name,
            String code,
            String addressLine,
            String country,
            String city,
            String state,
            String pincode,
            String phone,
            String whatsappNumber,
            String email,
            String mapLink,
            String mapEmbedUrl,
            boolean active,
            Instant createdAt,
            Instant updatedAt,
            long version) {

        static LocationResponse from(Location l) {
            return new LocationResponse(l.getId(), l.getName(), l.getCode(), l.getAddressLine(), l.getCountry(), l.getCity(),
                    l.getState(), l.getPincode(), l.getPhone(), l.getWhatsappNumber(), l.getEmail(), l.getMapLink(),
                    l.getMapEmbedUrl(), l.isActive(), l.getCreatedAt(), l.getUpdatedAt(), l.getVersion());
        }
    }
}
