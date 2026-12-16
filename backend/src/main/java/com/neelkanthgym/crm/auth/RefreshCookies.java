package com.neelkanthgym.crm.auth;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Builds the HttpOnly refresh cookie and guards the cookie-authenticated endpoints against CSRF. */
@Component
@RequiredArgsConstructor
public class RefreshCookies {

    private static final String COOKIE_PATH = "/api/v1/auth";

    private final AppProperties props;

    public ResponseCookie issue(String value) {
        return base(value, props.security().refreshTokenTtl());
    }

    public ResponseCookie clear() {
        return base("", Duration.ZERO);
    }

    public String name() {
        return props.security().refreshCookie().name();
    }

    /**
     * Cookie-authenticated endpoints refuse browser requests from an origin we do not list. Together
     * with SameSite=Strict this replaces CSRF tokens for this stateless API.
     */
    public void requireAllowedOrigin(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !props.security().corsAllowedOrigins().contains(origin)) {
            throw ApiException.forbidden("Origin not allowed");
        }
    }

    private ResponseCookie base(String value, Duration maxAge) {
        AppProperties.RefreshCookie c = props.security().refreshCookie();
        ResponseCookie.ResponseCookieBuilder b = ResponseCookie.from(c.name(), value)
                .httpOnly(true)
                .secure(c.secure())
                .sameSite(c.sameSite())
                .path(COOKIE_PATH)
                .maxAge(maxAge);
        if (c.domain() != null && !c.domain().isBlank()) {
            b.domain(c.domain());
        }
        return b.build();
    }
}
