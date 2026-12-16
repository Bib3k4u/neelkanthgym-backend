package com.neelkanthgym.crm.config;

import com.neelkanthgym.crm.security.CurrentUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableJpaAuditing
@EnableScheduling
public class JpaConfig {

    /** Fills created_by / updated_by with the signed-in staff id (empty for system actions). */
    @Bean
    AuditorAware<UUID> auditorAware(CurrentUser currentUser) {
        return () -> Optional.ofNullable(currentUser.idOrNull());
    }
}
