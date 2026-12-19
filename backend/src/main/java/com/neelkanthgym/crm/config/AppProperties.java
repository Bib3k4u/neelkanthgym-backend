package com.neelkanthgym.crm.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Typed, validated application settings. A bad or missing secret stops the app at startup. */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @NotNull Security security,
        @Valid @NotNull Bootstrap bootstrap,
        @Valid @DefaultValue Media media,
        @Valid @DefaultValue PublicSite publicSite) {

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

    /**
     * Seeds the very first SuperAdmin (ignored once any SuperAdmin exists) and, separately, the gym's owner:
     * a second SuperAdmin who is marked as the owner. The owner is created once, when nobody has that email yet.
     */
    public record Bootstrap(String superadminEmail, String superadminPhone, String superadminUsername,
            String ownerEmail, String ownerName, String ownerPhone) {
    }

    /** Image storage. {@code cloudinaryUrl} is {@code cloudinary://KEY:SECRET@CLOUD}; blank leaves uploads switched off. */
    public record Media(String cloudinaryUrl) {
    }

    /**
     * The website that reads /api/v1/public. It must send {@code apiKey} in X-Website-Key; with no key set
     * those endpoints answer 401 to everyone.
     */
    public record PublicSite(List<String> corsAllowedOrigins, String apiKey) {
        public PublicSite {
            corsAllowedOrigins = corsAllowedOrigins == null ? List.of() : List.copyOf(corsAllowedOrigins);
        }
    }
}
