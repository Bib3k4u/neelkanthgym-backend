package com.neelkanthgym.crm.security;

import java.util.Optional;
import java.util.UUID;

/**
 * Port used by the security layer to load a caller. Implemented by the staff module so that
 * security never depends on staff persistence (keeps the package dependency one-directional).
 */
public interface PrincipalProvider {

    /** Empty when the staff member does not exist, is inactive, deleted or may not log in. */
    Optional<StaffPrincipal> findActivePrincipal(UUID staffId);
}
