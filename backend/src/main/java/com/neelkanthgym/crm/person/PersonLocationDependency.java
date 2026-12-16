package com.neelkanthgym.crm.person;

import com.neelkanthgym.crm.location.LocationDependency;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** A location that has people (or ever moved people) cannot be deleted; deactivate it instead. */
@Component
@RequiredArgsConstructor
class PersonLocationDependency implements LocationDependency {

    private final JdbcClient jdbc;

    @Override
    public Optional<String> blocker(UUID locationId) {
        long people = jdbc.sql("SELECT count(*) FROM person WHERE location_id = :id")
                .param("id", locationId).query(Long.class).single();
        if (people > 0) {
            return Optional.of(people + (people == 1 ? " person (lead, trial or member) belongs" : " people (leads, trials and members) belong") + " to it");
        }
        long history = jdbc.sql("SELECT count(*) FROM person_trial WHERE location_id = :id")
                .param("id", locationId).query(Long.class).single()
                + jdbc.sql("SELECT count(*) FROM person_transfer WHERE from_location_id = :id OR to_location_id = :id")
                .param("id", locationId).query(Long.class).single();
        return history > 0 ? Optional.of("it appears in trial or transfer history") : Optional.empty();
    }

    @Override
    public void cleanup(UUID locationId) {
        // nothing: a deletable location has no people data
    }
}
