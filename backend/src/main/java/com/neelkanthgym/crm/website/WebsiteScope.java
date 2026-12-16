package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.location.Location;
import com.neelkanthgym.crm.location.LocationRepository;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.security.StaffPrincipal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Who may touch which website content: a branch's content by that branch's admins, gym-wide content by the SuperAdmin only. */
@Component
@RequiredArgsConstructor
class WebsiteScope {

    private final CurrentUser currentUser;
    private final LocationRepository locations;

    boolean canEdit(UUID locationId) {
        StaffPrincipal me = currentUser.require();
        return locationId == null ? me.isSuperAdmin() : me.canAccessLocation(locationId);
    }

    boolean canSee(UUID locationId) {
        return locationId == null || currentUser.require().canAccessLocation(locationId);
    }

    void requireEdit(UUID locationId) {
        if (!canEdit(locationId)) {
            throw ApiException.forbidden(locationId == null
                    ? "Only the owner can change content that is shown for every branch"
                    : "You do not have access to this location");
        }
    }

    /** Fails with 422 for a branch that does not exist or is switched off. */
    void requireActiveLocation(UUID locationId) {
        if (locationId == null) {
            return;
        }
        Location l = locations.findById(locationId).orElseThrow(() -> ApiException.rule("That branch does not exist"));
        if (!l.isActive()) {
            throw ApiException.rule("That branch is switched off");
        }
    }
}
