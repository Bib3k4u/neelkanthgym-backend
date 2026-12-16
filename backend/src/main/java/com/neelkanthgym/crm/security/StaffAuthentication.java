package com.neelkanthgym.crm.security;

import java.util.ArrayList;
import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Authenticated caller. Permissions are exposed as authorities, roles as ROLE_*. */
public class StaffAuthentication extends AbstractAuthenticationToken {

    private final StaffPrincipal principal;

    public StaffAuthentication(StaffPrincipal principal) {
        super(authoritiesOf(principal));
        this.principal = principal;
        setAuthenticated(true);
    }

    private static List<GrantedAuthority> authoritiesOf(StaffPrincipal principal) {
        List<GrantedAuthority> list = new ArrayList<>();
        principal.permissions().forEach(p -> list.add(new SimpleGrantedAuthority(p.name())));
        principal.roles().forEach(r -> list.add(new SimpleGrantedAuthority("ROLE_" + r.name())));
        return list;
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    @Override
    public StaffPrincipal getPrincipal() {
        return principal;
    }
}
