import { describe, expect, it } from "vitest";
import { digitsOnly, sanitizeMoney, sanitizePhoneDigits } from "./inputs";

describe("input clean-up", () => {
  it("keeps digits only, with an optional cap", () => {
    expect(digitsOnly("12ab-34")).toBe("1234");
    expect(digitsOnly("123456789", 6)).toBe("123456");
  });

  it("removes leading zeros from money as it is typed", () => {
    expect(sanitizeMoney("0200")).toBe("200");
    expect(sanitizeMoney("00")).toBe("0");
    expect(sanitizeMoney("0")).toBe("0");
    expect(sanitizeMoney("007.5")).toBe("7.5");
    expect(sanitizeMoney(".5")).toBe("0.5");
    expect(sanitizeMoney("1,499.509")).toBe("1499.50");
    expect(sanitizeMoney("12.3.4")).toBe("12.34");
    expect(sanitizeMoney("abc")).toBe("");
    expect(sanitizeMoney("1500.")).toBe("1500.");
  });

  it("limits phone numbers to 10 digits after the country code", () => {
    expect(sanitizePhoneDigits("98111 22233", "91")).toBe("9811122233");
    expect(sanitizePhoneDigits("98111222334455", "91")).toBe("9811122233");
    expect(sanitizePhoneDigits("+91 98111 22233", "91")).toBe("9811122233");
    expect(sanitizePhoneDigits("919811122233", "91")).toBe("9811122233");
    expect(sanitizePhoneDigits("09811122233", "91")).toBe("9811122233");
    expect(sanitizePhoneDigits("98a-11", "91")).toBe("9811");
    expect(sanitizePhoneDigits("+971 50 123 4567", "971")).toBe("501234567");
  });
});
