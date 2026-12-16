package com.neelkanthgym.crm.auth;

/** Port for verifying a Google ID token; swapped for a fake in tests. */
public interface GoogleTokenVerifier {

    /** @throws com.neelkanthgym.crm.common.error.ApiException (401) when the token is not valid */
    GoogleIdentity verify(String idToken);
}
