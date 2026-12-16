package com.neelkanthgym.crm.common.util;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** "Today" as the gym understands it (India), independent of the server's own time zone. */
@Component
public class BusinessClock {

    private final Clock clock;
    private final ZoneId zone;

    public BusinessClock(@Value("${app.business-zone:Asia/Kolkata}") String zone) {
        this.zone = ZoneId.of(zone);
        this.clock = Clock.system(this.zone);
    }

    public ZoneId zone() {
        return zone;
    }

    /** The moment a business day begins (midnight in India). */
    public java.time.Instant startOfDay(LocalDate date) {
        return date.atStartOfDay(zone).toInstant();
    }

    public LocalDate dateOf(java.time.Instant instant) {
        return instant.atZone(zone).toLocalDate();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }
}
