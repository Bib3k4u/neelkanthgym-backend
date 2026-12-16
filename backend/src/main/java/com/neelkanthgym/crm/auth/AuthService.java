package com.neelkanthgym.crm.auth;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.auth.AuthDtos.AuthResponse;
import com.neelkanthgym.crm.auth.AuthDtos.AuthResult;
import com.neelkanthgym.crm.auth.AuthDtos.ClientInfo;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.error.ErrorCode;
import com.neelkanthgym.crm.config.AppProperties;
import com.neelkanthgym.crm.security.JwtService;
import com.neelkanthgym.crm.security.PrincipalProvider;
import com.neelkanthgym.crm.security.StaffAccessChangedEvent;
import com.neelkanthgym.crm.staff.StaffDtos.StaffResponse;
import com.neelkanthgym.crm.staff.StaffService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sign-in with Google, then our own session: a short-lived access JWT plus a rotating refresh
 * token. There is no self-registration: the Google account must match an existing staff member.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String UNAUTHORISED =
            "This Google account is not authorised. Ask the SuperAdmin to add you";

    private final GoogleTokenVerifier googleVerifier;
    private final StaffService staffService;
    private final PrincipalProvider principalProvider;
    private final JwtService jwtService;
    private final RefreshTokenRepository refreshTokens;
    private final AuditService audit;
    private final AppProperties props;

    @Transactional
    public AuthResult loginWithGoogle(String idToken, ClientInfo client) {
        GoogleIdentity identity = googleVerifier.verify(idToken);
        if (!identity.emailVerified()) {
            throw invalid("Google email is not verified");
        }
        UUID staffId = staffService.authenticateByEmail(identity.email()).orElseThrow(() -> {
            log.warn("Rejected sign-in for a Google account that is not an active staff member");
            return invalid(UNAUTHORISED);
        });
        audit.recordAs(staffId, "AUTH_LOGIN", "STAFF", staffId, null, null, Map.of("method", "google"));
        return issueSession(staffId, UUID.randomUUID(), client);
    }

    /** noRollbackFor: a detected token reuse must still commit the family revocation. */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String rawToken, ClientInfo client) {
        RefreshToken token = refreshTokens.findByHashForUpdate(hash(rawToken))
                .orElseThrow(() -> invalid("Session expired. Sign in again"));
        Instant now = Instant.now();
        if (token.getRevokedAt() != null) {
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            log.warn("Refresh token reuse detected for staff {}; session family revoked", token.getStaffId());
            throw invalid("Session expired. Sign in again");
        }
        if (token.getExpiresAt().isBefore(now)) {
            throw invalid("Session expired. Sign in again");
        }
        if (principalProvider.findActivePrincipal(token.getStaffId()).isEmpty()) {
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            throw invalid("Session expired. Sign in again");
        }
        token.setRevokedAt(now);
        return issueSession(token.getStaffId(), token.getFamilyId(), client);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokens.findByHashForUpdate(hash(rawToken))
                .ifPresent(t -> refreshTokens.revokeFamily(t.getFamilyId(), Instant.now()));
    }

    /** Runs inside the staff-change transaction so sessions end atomically with the change. */
    @EventListener
    @Transactional
    public void onStaffAccessChanged(StaffAccessChangedEvent event) {
        if (event.revokeSessions()) {
            refreshTokens.revokeAllForStaff(event.staffId(), Instant.now());
        }
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purgeExpiredTokens() {
        int removed = refreshTokens.deleteExpiredBefore(Instant.now().minusSeconds(7L * 24 * 3600));
        if (removed > 0) {
            log.info("Purged {} expired refresh tokens", removed);
        }
    }

    // --------------------------------------------------------------- helpers

    private AuthResult issueSession(UUID staffId, UUID familyId, ClientInfo client) {
        String raw = newRawToken();
        RefreshToken token = new RefreshToken();
        Instant now = Instant.now();
        token.setStaffId(staffId);
        token.setFamilyId(familyId);
        token.setTokenHash(hash(raw));
        token.setIssuedAt(now);
        token.setExpiresAt(now.plus(props.security().refreshTokenTtl()));
        token.setUserAgent(truncate(client.userAgent(), 300));
        token.setIpAddress(truncate(client.ipAddress(), 45));
        refreshTokens.save(token);

        StaffResponse staff = staffService.getForSession(staffId);
        AuthResponse body = new AuthResponse(
                jwtService.issueAccessToken(staffId), "Bearer", jwtService.accessTokenTtl().toSeconds(), staff);
        return new AuthResult(body, raw);
    }

    private static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String truncate(String s, int max) {
        return s == null ? null : (s.length() <= max ? s : s.substring(0, max));
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS, message);
    }
}
