package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.Role;
import com.neelkanthgym.crm.security.RolePermissions;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.TreeMap;
import java.util.TreeSet;

public final class StaffDtos {

    private static final String USERNAME = "^[A-Za-z0-9._-]{3,32}$";
    private static final String USERNAME_OR_BLANK = "^([A-Za-z0-9._-]{3,32})?$";
    private static final String USERNAME_MSG = "Username must be 3-32 characters: letters, digits, dot, dash, underscore";
    private static final String HTTPS = "^https://\\S+$";

    private StaffDtos() {
    }

    /**
     * SuperAdmin creates a staff member. Email is optional unless login is enabled. Phone is optional (a coach
     * who only appears on the website needs none) and a blank username is generated from the name.
     */
    public record CreateStaffRequest(
            @Pattern(regexp = USERNAME_OR_BLANK, message = USERNAME_MSG) String username,
            @Size(max = 20) String phone,
            @Email @Size(max = 254) String email,
            @Size(max = 120) String fullName,
            @NotEmpty Set<Role> roles,
            Set<UUID> locationIds,
            @NotNull Boolean loginEnabled) {
    }

    /** Replaces the editable profile fields. Send null/blank to clear an optional field. */
    public record UpdateStaffProfileRequest(
            @NotBlank @Pattern(regexp = USERNAME, message = USERNAME_MSG) String username,
            @Size(max = 20) String phone,
            @Email @Size(max = 254) String email,
            @Size(max = 120) String fullName,
            @Size(max = 1000) String bio,
            @Size(max = 500) @Pattern(regexp = HTTPS, message = "Must be an https URL") String photoUrl) {
    }

    /** Replaces roles, location access, login switch, active flag and permission overrides. */
    public record UpdateStaffAccessRequest(
            @NotEmpty Set<Role> roles,
            Set<UUID> locationIds,
            @NotNull Boolean loginEnabled,
            @NotNull Boolean active,
            Map<Permission, Boolean> permissionOverrides) {
    }

    /** What a staff member may change about themselves (never roles or access). */
    public record UpdateSelfProfileRequest(
            @Size(max = 120) String fullName,
            @Size(max = 1000) String bio,
            @Size(max = 500) @Pattern(regexp = HTTPS, message = "Must be an https URL") String photoUrl) {
    }

    /** Whether and how a person appears on the public website. A non-blank {@code fullName} renames them. */
    /** The people of one branch in the order they should appear on the website, first on top. */
    public record WebsiteOrderRequest(@NotNull @Size(min = 1, max = 200) java.util.List<java.util.UUID> staffIds) {
    }

    public record WebsiteProfileRequest(
            @Size(max = 120) String fullName,
            @NotNull Boolean showOnWebsite,
            @Size(max = 80) String title,
            @Min(0) @Max(9999) Integer order,
            Boolean owner) {
    }

    public record StaffResponse(
            UUID id,
            String username,
            String phone,
            String email,
            String fullName,
            String photoUrl,
            String bio,
            boolean photoUploaded,
            boolean showOnWebsite,
            String websiteTitle,
            int websiteOrder,
            boolean owner,
            boolean loginEnabled,
            boolean active,
            Instant lastLoginAt,
            Set<Role> roles,
            Set<UUID> locationIds,
            Map<Permission, Boolean> permissionOverrides,
            Set<Permission> effectivePermissions,
            Instant createdAt,
            Instant updatedAt,
            long version) {

        static StaffResponse from(Staff s) {
            return new StaffResponse(
                    s.getId(), s.getUsername(), s.getPhone(), s.getEmail(), s.getFullName(), s.getPhotoUrl(),
                    s.getBio(), s.getPhotoPublicId() != null, s.isShowOnWebsite(), s.getWebsiteTitle(),
                    s.getWebsiteOrder(), s.isOwner(), s.isLoginEnabled(), s.isActive(), s.getLastLoginAt(),
                    new TreeSet<>(s.getRoles()), new TreeSet<>(s.getLocationIds()),
                    new TreeMap<>(s.getPermissionOverrides()),
                    new TreeSet<>(RolePermissions.effective(s.getRoles(), s.getPermissionOverrides())),
                    s.getCreatedAt(), s.getUpdatedAt(), s.getVersion());
        }
    }
}
