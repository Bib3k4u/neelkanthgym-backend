package com.neelkanthgym.crm.payment;

import com.neelkanthgym.crm.location.LocationDependency;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** A location with money recorded against it must stay (the ledger is permanent); empty bookkeeping is removed with it. */
@Component
@RequiredArgsConstructor
class PaymentLocationDependency implements LocationDependency {

    private final JdbcClient jdbc;

    @Override
    public Optional<String> blocker(UUID locationId) {
        long payments = jdbc.sql("SELECT count(*) FROM payment WHERE location_id = :id").param("id", locationId).query(Long.class).single();
        long memberships = jdbc.sql("SELECT count(*) FROM membership WHERE location_id = :id").param("id", locationId).query(Long.class).single();
        if (payments > 0 || memberships > 0) {
            return Optional.of("it has payments or memberships on record");
        }
        return Optional.empty();
    }

    @Override
    public void cleanup(UUID locationId) {
        jdbc.sql("DELETE FROM receipt_counter WHERE location_id = :id").param("id", locationId).update();
        jdbc.sql("DELETE FROM import_batch WHERE location_id = :id").param("id", locationId).update();
    }
}
