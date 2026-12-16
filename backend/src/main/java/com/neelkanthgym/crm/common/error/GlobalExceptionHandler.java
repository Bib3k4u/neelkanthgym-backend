package com.neelkanthgym.crm.common.error;

import com.neelkanthgym.crm.common.web.RequestIdFilter;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Turns every failure into an RFC 9457 {@link ProblemDetail} with a stable {@code code} and the
 * request id, so clients and logs can be correlated and no stack trace ever leaks.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Unique-constraint names -> friendly messages (fallback for races the service pre-checks miss). */
    private static final Map<String, String> CONSTRAINT_MESSAGES = Map.of(
            "uq_staff_username", "Username is already in use",
            "uq_staff_phone", "Phone number is already in use",
            "uq_staff_email", "Email is already in use",
            "uq_location_code", "Location code is already in use",
            "uq_location_name", "Location name is already in use",
            "uq_plan_name", "A plan with this name already exists",
            "uq_plan_price_version", "A price for that date already exists",
            "uq_location_fee_version", "A fee for that date already exists",
            "uq_person_phone", "This phone number already belongs to someone");

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> handleApi(ApiException ex) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> handleBodyValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> Map.of("field", f.getField(), "message", String.valueOf(f.getDefaultMessage())))
                .toList();
        return build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Request validation failed", errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> handleConstraint(ConstraintViolationException ex) {
        List<Map<String, String>> errors = ex.getConstraintViolations().stream()
                .map(v -> Map.of("field", v.getPropertyPath().toString(), "message", v.getMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Request validation failed", errors);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ProblemDetail> handleMalformed(Exception ex) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST, "Malformed request", null);
    }

    @ExceptionHandler(MissingRequestCookieException.class)
    ResponseEntity<ProblemDetail> handleMissingCookie(MissingRequestCookieException ex) {
        return build(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED, "Not signed in", null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> handleIntegrity(DataIntegrityViolationException ex) {
        String detail = String.valueOf(ex.getMostSpecificCause().getMessage());
        for (var entry : CONSTRAINT_MESSAGES.entrySet()) {
            if (detail.contains(entry.getKey())) {
                return build(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_VALUE, entry.getValue(), null);
            }
        }
        log.warn("Data integrity violation: {}", detail);
        return build(HttpStatus.CONFLICT, ErrorCode.CONFLICT, "The change conflicts with existing data", null);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> handleOptimisticLock(OptimisticLockingFailureException ex) {
        return build(HttpStatus.CONFLICT, ErrorCode.CONCURRENT_MODIFICATION,
                "Someone else changed this record. Reload and try again", null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "You do not have permission to do this", null);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> handleAuth(AuthenticationException ex) {
        return build(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED, "Authentication required", null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleAny(Exception ex) {
        log.error("Unhandled error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
                "Something went wrong. Quote the request id to support", null);
    }

    /** Shared with the security filter chain so 401/403 look identical to controller errors. */
    public static ProblemDetail problem(HttpStatus status, ErrorCode code, String message, Object errors) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, message);
        pd.setTitle(status.getReasonPhrase());
        pd.setProperty("code", code.name());
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) {
            pd.setProperty("requestId", requestId);
        }
        if (errors != null) {
            pd.setProperty("errors", errors);
        }
        return pd;
    }

    private static ResponseEntity<ProblemDetail> build(HttpStatus status, ErrorCode code, String message, Object errors) {
        return ResponseEntity.status(status).body(problem(status, code, message, errors));
    }
}
