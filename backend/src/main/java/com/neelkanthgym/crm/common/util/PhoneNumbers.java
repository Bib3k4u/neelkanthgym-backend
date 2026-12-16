package com.neelkanthgym.crm.common.util;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.error.ErrorCode;

/**
 * Normalises phone numbers to E.164 so uniqueness checks are reliable ("98106 42646", "09810642646"
 * and "+91-9810642646" are the same person). Bare Indian numbers get +91; other countries must
 * include their own "+" prefix.
 */
public final class PhoneNumbers {

    private PhoneNumbers() {
    }

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw invalid();
        }
        String trimmed = raw.trim();
        boolean international = trimmed.startsWith("+");
        String digits = trimmed.replaceAll("\\D", "");

        if (international) {
            if (digits.length() < 8 || digits.length() > 15 || digits.startsWith("0")) {
                throw invalid();
            }
            if (digits.startsWith("91") && digits.length() != 12) {
                throw invalid();
            }
            return "+" + digits;
        }
        if (digits.startsWith("00")) {
            return normalize("+" + digits.substring(2));
        }
        if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        } else if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        }
        if (digits.length() != 10 || digits.charAt(0) < '6') {
            throw invalid();
        }
        return "+91" + digits;
    }

    private static ApiException invalid() {
        return ApiException.badRequest(ErrorCode.INVALID_PHONE, "Enter a valid phone number");
    }
}
