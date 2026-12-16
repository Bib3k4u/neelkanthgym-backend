package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.location.LocationDependency;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Prices and fees alone never block deleting a location: they are set-up data, not history. They are
 * removed with it. (Once members and payments exist, those modules will block instead.)
 */
@Component
@RequiredArgsConstructor
class PricingLocationDependency implements LocationDependency {

    private final JdbcClient jdbc;

    @Override
    public Optional<String> blocker(UUID locationId) {
        return Optional.empty();
    }

    @Override
    public void cleanup(UUID locationId) {
        for (String table : new String[] {"plan_price", "plan_location", "location_fee"}) {
            jdbc.sql("DELETE FROM " + table + " WHERE location_id = :id").param("id", locationId).update();
        }
    }
}
