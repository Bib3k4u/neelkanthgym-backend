import {
  getCountries,
  getCountryCallingCode,
  getExampleNumber,
  parsePhoneNumberFromString,
  type CountryCode,
} from "libphonenumber-js";
import examples from "libphonenumber-js/mobile/examples";

/** Everything the phone box needs to know about countries. The backend stores numbers as E.164 ("+919810642646"). */

export const DEFAULT_COUNTRY: CountryCode = "IN";

export interface DialCountry {
  iso: CountryCode;
  name: string;
  dialCode: string;
}

const names = new Intl.DisplayNames(["en"], { type: "region" });

let cache: DialCountry[] | null = null;

/** All countries, India first (this is an Indian gym), then alphabetical. */
export function dialCountries(): DialCountry[] {
  cache ??= getCountries()
    .map((iso) => ({ iso, name: names.of(iso) ?? iso, dialCode: getCountryCallingCode(iso) }))
    .sort((a, b) => (a.iso === DEFAULT_COUNTRY ? -1 : b.iso === DEFAULT_COUNTRY ? 1 : a.name.localeCompare(b.name)));
  return cache;
}

export function dialCodeOf(iso: CountryCode): string {
  return getCountryCallingCode(iso);
}

/** Splits a stored E.164 number into country and national digits. Unknown or partial input falls back to India. */
export function splitE164(value: string): { country: CountryCode; national: string } {
  if (!value.startsWith("+")) {
    return { country: DEFAULT_COUNTRY, national: value.replace(/\D/g, "") };
  }
  const parsed = parsePhoneNumberFromString(value);
  if (parsed?.country) {
    return { country: parsed.country, national: parsed.nationalNumber };
  }
  const digits = value.slice(1).replace(/\D/g, "");
  for (const length of [3, 2, 1]) {
    const match = dialCountries().find((c) => c.dialCode === digits.slice(0, length));
    if (match) {
      return { country: match.iso, national: digits.slice(length) };
    }
  }
  return { country: DEFAULT_COUNTRY, national: digits };
}

export function joinE164(country: CountryCode, national: string): string {
  const digits = national.replace(/\D/g, "");
  return digits ? `+${dialCodeOf(country)}${digits}` : "";
}

/** A sample number for the placeholder, e.g. "98765 43210" for India. */
export function examplePlaceholder(country: CountryCode): string {
  const example = getExampleNumber(country, examples);
  // International format without the "+91 " prefix, since the code is already shown beside the box.
  return example ? example.formatInternational().replace(`+${example.countryCallingCode} `, "") : "Phone number";
}

/** Returns an error message, or null when the number is fine. An empty value is valid (callers decide if it is required). */
export function phoneError(value: string): string | null {
  if (!value) {
    return null;
  }
  const { country, national } = splitE164(value);
  if (country === "IN") {
    return /^[6-9]\d{9}$/.test(national) ? null : "Enter a 10-digit Indian mobile number";
  }
  return parsePhoneNumberFromString(value)?.isValid() ? null : "Enter a valid phone number";
}
