package com.neelkanthgym.crm.security;

import com.neelkanthgym.crm.common.error.ApiException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Access to the signed-in staff member from anywhere in the service layer. */
@Component
public class CurrentUser {

    public StaffPrincipal require() {
        StaffPrincipal principal = principalOrNull();
        if (principal == null) {
            throw ApiException.unauthenticated("Authentication required");
        }
        return principal;
    }

    public StaffPrincipal principalOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth instanceof StaffAuthentication sa ? sa.getPrincipal() : null;
    }

    public UUID idOrNull() {
        StaffPrincipal p = principalOrNull();
        return p == null ? null : p.id();
    }
}
