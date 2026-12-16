package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.location.LocationDependency;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Gallery photos and notices tied to a branch must be removed (or moved) before the branch can be deleted. */
@Component
@RequiredArgsConstructor
class WebsiteLocationDependency implements LocationDependency {

    private final JdbcClient jdbc;

    @Override
    public Optional<String> blocker(UUID locationId) {
        long photos = jdbc.sql("SELECT count(*) FROM gallery_image WHERE location_id = :id").param("id", locationId).query(Long.class).single();
        long notices = jdbc.sql("SELECT count(*) FROM notice WHERE location_id = :id").param("id", locationId).query(Long.class).single();
        if (photos > 0 || notices > 0) {
            return Optional.of("it has website photos or notices; remove them first");
        }
        return Optional.empty();
    }

    @Override
    public void cleanup(UUID locationId) {
        // nothing of its own to remove
    }
}
