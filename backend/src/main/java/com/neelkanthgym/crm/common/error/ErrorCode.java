package com.neelkanthgym.crm.common.error;

/** Stable, machine-readable error identifiers returned to API clients. */
public enum ErrorCode {
    VALIDATION_FAILED,
    MALFORMED_REQUEST,
    UNAUTHENTICATED,
    INVALID_CREDENTIALS,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    DUPLICATE_VALUE,
    BUSINESS_RULE_VIOLATION,
    INVALID_PHONE,
    CONCURRENT_MODIFICATION,
    MEDIA_NOT_CONFIGURED,
    INTERNAL_ERROR
}
