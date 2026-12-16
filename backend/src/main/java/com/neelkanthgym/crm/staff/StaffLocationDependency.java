package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.location.LocationDependency;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** A location with staff assigned cannot be deleted; move them elsewhere first. Removed staff do not count. */
@Component
@RequiredArgsConstructor
class StaffLocationDependency implements LocationDependency {

    private final JdbcClient jdbc;

    @Override
    public Optional<String> blocker(UUID locationId) {
        Long count = jdbc.sql("""
                SELECT count(*) FROM staff_location sl JOIN staff s ON s.id = sl.staff_id
                WHERE sl.location_id = :id AND s.deleted_at IS NULL
                """).param("id", locationId).query(Long.class).single();
        return count == 0 ? Optional.empty()
                : Optional.of(count + (count == 1 ? " staff member is" : " staff members are") + " assigned to it");
    }

    @Override
    public void cleanup(UUID locationId) {
        jdbc.sql("DELETE FROM staff_location WHERE location_id = :id").param("id", locationId).update();
    }
}
