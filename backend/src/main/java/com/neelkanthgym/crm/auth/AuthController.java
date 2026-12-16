package com.neelkanthgym.crm.auth;

import com.neelkanthgym.crm.auth.AuthDtos.AuthResponse;
import com.neelkanthgym.crm.auth.AuthDtos.AuthResult;
import com.neelkanthgym.crm.auth.AuthDtos.ClientInfo;
import com.neelkanthgym.crm.auth.AuthDtos.GoogleLoginRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshCookies cookies;

    @PostMapping("/google")
    public ResponseEntity<AuthResponse> google(@Valid @RequestBody GoogleLoginRequest body,
            HttpServletRequest request) {
        cookies.requireAllowedOrigin(request);
        return respond(authService.loginWithGoogle(body.idToken(), client(request)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = "${app.security.refresh-cookie.name}") String refreshToken,
            HttpServletRequest request) {
        cookies.requireAllowedOrigin(request);
        return respond(authService.refresh(refreshToken, client(request)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "${app.security.refresh-cookie.name}", required = false) String refreshToken,
            HttpServletRequest request) {
        cookies.requireAllowedOrigin(request);
        authService.logout(refreshToken);
        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
                .build();
    }

    private ResponseEntity<AuthResponse> respond(AuthResult result) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.issue(result.refreshToken()).toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(result.response());
    }

    private static ClientInfo client(HttpServletRequest request) {
        return new ClientInfo(request.getHeader(HttpHeaders.USER_AGENT), request.getRemoteAddr());
    }
}
