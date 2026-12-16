import { describe, expect, it } from "vitest";
import { formatPhone } from "./format";
import { dialCountries, joinE164, phoneError, splitE164 } from "./phone";

describe("phone numbers", () => {
  it("lists India first, with its dial code", () => {
    const first = dialCountries()[0];
    expect(first).toMatchObject({ iso: "IN", dialCode: "91" });
    expect(dialCountries().length).toBeGreaterThan(200);
  });

  it("joins and splits E.164", () => {
    expect(joinE164("IN", "98111 22233")).toBe("+919811122233");
    expect(joinE164("IN", "")).toBe("");
    expect(splitE164("+919811122233")).toEqual({ country: "IN", national: "9811122233" });
    expect(splitE164("+971501234567")).toEqual({ country: "AE", national: "501234567" });
  });

  it("falls back to India for empty or partial input", () => {
    expect(splitE164("")).toEqual({ country: "IN", national: "" });
    expect(splitE164("+9198")).toEqual({ country: "IN", national: "98" });
  });

  it("validates Indian mobiles strictly and others by their own rules", () => {
    expect(phoneError("")).toBeNull();
    expect(phoneError("+919811122233")).toBeNull();
    expect(phoneError("+911234567890")).not.toBeNull();
    expect(phoneError("+9198111")).not.toBeNull();
    expect(phoneError("+971501234567")).toBeNull();
    expect(phoneError("+97150")).not.toBeNull();
  });

  it("formats for display", () => {
    expect(formatPhone("+919811122233")).toBe("+91 98111 22233");
    expect(formatPhone("+971501234567")).toBe("+971 50 123 4567");
    expect(formatPhone("not a number")).toBe("not a number");
  });
});
