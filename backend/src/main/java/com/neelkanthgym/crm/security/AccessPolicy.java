package com.neelkanthgym.crm.security;

import com.neelkanthgym.crm.common.error.ApiException;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Location scoping rules, applied in the service layer on every request. Permissions answer
 * "may you do this kind of thing"; this answers "may you do it at this location".
 */
@Component
@RequiredArgsConstructor
public class AccessPolicy {

    private final CurrentUser currentUser;

    public void requireLocation(UUID locationId) {
        if (!currentUser.require().canAccessLocation(locationId)) {
            throw ApiException.forbidden("You do not have access to this location");
        }
    }

    public void requireAnyLocation(Collection<UUID> locationIds) {
        locationIds.forEach(this::requireLocation);
    }

    public void requirePermission(Permission permission) {
        if (!currentUser.require().has(permission)) {
            throw ApiException.forbidden("You do not have permission to do this");
        }
    }

    /** Locations the caller may see, or empty set meaning "all" is expressed by {@link #isUnrestricted()}. */
    public Set<UUID> visibleLocationIds() {
        return currentUser.require().locationIds();
    }

    public boolean isUnrestricted() {
        return currentUser.require().isSuperAdmin();
    }
}
