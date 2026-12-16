package com.neelkanthgym.crm.security;

import java.util.Set;
import java.util.UUID;

/** Immutable snapshot of who is calling: identity, roles, locations and effective permissions. */
public record StaffPrincipal(
        UUID id, String username, Set<Role> roles, Set<UUID> locationIds, Set<Permission> permissions) {

    public boolean isSuperAdmin() {
        return roles.contains(Role.SUPER_ADMIN);
    }

    public boolean has(Permission permission) {
        return permissions.contains(permission);
    }

    /** SuperAdmin can act on every location; everyone else only on their assigned ones. */
    public boolean canAccessLocation(UUID locationId) {
        return isSuperAdmin() || locationIds.contains(locationId);
    }
}
