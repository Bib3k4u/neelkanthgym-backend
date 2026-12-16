package com.neelkanthgym.crm.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Typed, validated application settings. A bad or missing secret stops the app at startup. */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(@Valid @NotNull Security security, @Valid @NotNull Bootstrap bootstrap) {

    public record Security(
            @NotBlank String issuer,
            @NotBlank @Size(min = 32, message = "JWT secret must be at least 32 characters") String jwtSecret,
            @NotNull Duration accessTokenTtl,
            @NotNull Duration refreshTokenTtl,
            @NotEmpty List<String> googleClientIds,
            @NotEmpty List<String> corsAllowedOrigins,
            @Valid @NotNull RefreshCookie refreshCookie) {
    }

    public record RefreshCookie(@NotBlank String name, boolean secure, @NotBlank String sameSite, String domain) {
    }

    /** Seeds the very first SuperAdmin. Ignored once any SuperAdmin exists. */
    public record Bootstrap(String superadminEmail, String superadminPhone, String superadminUsername) {
    }
}
