package com.neelkanthgym.crm.support;

import com.neelkanthgym.crm.auth.GoogleIdentity;
import com.neelkanthgym.crm.auth.GoogleTokenVerifier;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.error.ErrorCode;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;

/** Token format: "ok:<email>" or "unverified:<email>". Anything else is an invalid token. */
@TestConfiguration
public class FakeGoogleVerifierConfig {

    @Bean
    @Primary
    GoogleTokenVerifier fakeGoogleVerifier() {
        return idToken -> {
            if (idToken.startsWith("ok:")) {
                return new GoogleIdentity("sub-" + idToken, idToken.substring(3), true, "Test User");
            }
            if (idToken.startsWith("unverified:")) {
                return new GoogleIdentity("sub-" + idToken, idToken.substring(11), false, "Test User");
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS, "Google sign-in failed");
        };
    }
}
