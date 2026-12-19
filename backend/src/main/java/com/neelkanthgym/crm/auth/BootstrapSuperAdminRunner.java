package com.neelkanthgym.crm.auth;

import com.neelkanthgym.crm.config.AppProperties;
import com.neelkanthgym.crm.staff.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the very first SuperAdmin so someone can sign in at all. Does nothing once a SuperAdmin
 * exists, so it is safe to leave configured.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BootstrapSuperAdminRunner implements ApplicationRunner {

    private final AppProperties props;
    private final StaffService staffService;

    @Override
    public void run(ApplicationArguments args) {
        seedFirstSuperAdmin();
        seedOwner();
    }

    private void seedFirstSuperAdmin() {
        AppProperties.Bootstrap cfg = props.bootstrap();
        if (isBlank(cfg.superadminEmail())) {
            if (!staffService.superAdminExists()) {
                log.warn("No SuperAdmin exists and BOOTSTRAP_SUPERADMIN_EMAIL is not set: nobody can sign in yet");
            }
            return;
        }
        if (staffService.superAdminExists()) {
            return;
        }
        if (isBlank(cfg.superadminPhone())) {
            throw new IllegalStateException("BOOTSTRAP_SUPERADMIN_PHONE is required to create the first SuperAdmin");
        }
        String username = isBlank(cfg.superadminUsername()) ? "superadmin" : cfg.superadminUsername();
        staffService.createBootstrapSuperAdmin(username, cfg.superadminPhone(), cfg.superadminEmail());
        log.info("Created the first SuperAdmin '{}'. Sign in with that Google account", username);
    }

    /** The gym's owner signs in as a second SuperAdmin. Created once; an existing account is never touched. */
    private void seedOwner() {
        AppProperties.Bootstrap cfg = props.bootstrap();
        if (isBlank(cfg.ownerEmail())) {
            return;
        }
        if (staffService.createBootstrapOwner(cfg.ownerEmail(), cfg.ownerName(), cfg.ownerPhone())) {
            log.info("Created the owner account for {}. They sign in with that Google account", cfg.ownerEmail());
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
