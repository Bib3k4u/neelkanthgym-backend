package com.neelkanthgym.crm.auth;

import com.neelkanthgym.crm.staff.StaffDtos.StaffResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    /** The ID token returned by Google Identity Services in the browser. */
    public record GoogleLoginRequest(@NotBlank @Size(max = 4096) String idToken) {
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, StaffResponse staff) {
    }

    public record ClientInfo(String userAgent, String ipAddress) {
    }

    /** Service-level result: the cookie value never appears in a JSON body. */
    record AuthResult(AuthResponse response, String refreshToken) {
    }
}
