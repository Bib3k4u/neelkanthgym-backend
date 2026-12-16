import type { ChangeEvent } from "react";

/** Clean-up rules for typed input, so forms never hold half-valid junk. */

/** Digits only, optionally capped at {@code max} characters. */
export function digitsOnly(value: string, max?: number): string {
  const digits = value.replace(/\D/g, "");
  return max === undefined ? digits : digits.slice(0, max);
}

/**
 * Rupees as typed: digits and one dot, at most two decimals, no leading zeros ("0200" becomes "200",
 * "00.5" becomes "0.5").
 */
export function sanitizeMoney(value: string): string {
  const cleaned = value.replace(/[^\d.]/g, "");
  const dot = cleaned.indexOf(".");
  const whole = (dot === -1 ? cleaned : cleaned.slice(0, dot)).replace(/^0+(?=\d)/, "");
  if (dot === -1) {
    return whole;
  }
  const decimals = cleaned.slice(dot + 1).replace(/\./g, "").slice(0, 2);
  return `${whole === "" ? "0" : whole}.${decimals}`;
}

/** A phone number's own digits (no country code), at most 10. Pasting "+91 98111 22233" or "09811122233" still works. */
export function sanitizePhoneDigits(raw: string, dialCode: string): string {
  let digits = raw.replace(/\D/g, "");
  const international = raw.trim().startsWith("+");
  if (international && digits.startsWith(dialCode)) {
    digits = digits.slice(dialCode.length);
  } else if (dialCode === "91" && digits.length > 10) {
    digits = digits.startsWith("91") && digits.length === 12 ? digits.slice(2) : digits.replace(/^0+/, "");
  }
  return digits.slice(0, 10);
}

/** Wraps a react-hook-form `register(...)` result so the field only ever accepts digits. */
export function withDigits<T extends { onChange: (event: ChangeEvent<HTMLInputElement>) => unknown }>(registration: T, max?: number): T {
  return {
    ...registration,
    onChange: (event: ChangeEvent<HTMLInputElement>) => {
      event.target.value = digitsOnly(event.target.value, max);
      return registration.onChange(event);
    },
  };
}
