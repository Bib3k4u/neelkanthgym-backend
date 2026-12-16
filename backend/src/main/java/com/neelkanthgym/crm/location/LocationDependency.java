package com.neelkanthgym.crm.location;

import java.util.Optional;
import java.util.UUID;

/**
 * Lets other modules say whether a location can be deleted, without the location module knowing their
 * tables. Each module that stores data tied to a location (staff now; members and payments later)
 * provides one.
 */
public interface LocationDependency {

    /** A reason the location must be kept (for example "2 staff members work there"), or empty if this module has no objection. */
    Optional<String> blocker(UUID locationId);

    /** Removes this module's leftovers for the location. Only called after every module agreed it is deletable. */
    void cleanup(UUID locationId);
}
