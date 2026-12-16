package com.neelkanthgym.crm.security;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * After the JWT signature is verified, loads the caller's current access. A token for a staff
 * member who has since been deactivated or deleted is rejected immediately.
 */
@Component
@RequiredArgsConstructor
public class StaffJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final PrincipalProvider principalProvider;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID staffId;
        try {
            staffId = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BadCredentialsException("Invalid token subject");
        }
        StaffPrincipal principal = principalProvider.findActivePrincipal(staffId)
                .orElseThrow(() -> new BadCredentialsException("Account is not active"));
        return new StaffAuthentication(principal);
    }
}
