package com.neelkanthgym.crm.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/** The REAL verifier (not the fake) must refuse anything that Google did not sign. */
class NimbusGoogleTokenVerifierTest {

    private final NimbusGoogleTokenVerifier verifier = new NimbusGoogleTokenVerifier(new AppProperties(
            new AppProperties.Security("iss", "x".repeat(32), Duration.ofMinutes(15), Duration.ofDays(30),
                    List.of("my-client.apps.googleusercontent.com"), List.of("http://localhost:3000"),
                    new AppProperties.RefreshCookie("crm_refresh", false, "Strict", null)),
            new AppProperties.Bootstrap(null, null, null, null, null, null), null, null));

    @Test
    void rejectsGarbage() {
        assertThatThrownBy(() -> verifier.verify("garbage")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> verifier.verify("a.b.c")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> verifier.verify("")).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsAWellFormedTokenThatGoogleDidNotSign() {
        var key = new SecretKeySpec("attacker-key-attacker-key-attacker-key".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        Instant now = Instant.now();
        String forged = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("https://accounts.google.com").audience(List.of("my-client.apps.googleusercontent.com"))
                        .subject("123").claim("email", "owner@gym.test").claim("email_verified", true)
                        .issuedAt(now).expiresAt(now.plusSeconds(600)).build())).getTokenValue();
        assertThatThrownBy(() -> verifier.verify(forged)).isInstanceOf(ApiException.class);
    }
}
