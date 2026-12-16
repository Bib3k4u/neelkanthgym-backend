import { describe, expect, it } from "vitest";
import { durationLabel, formatDate, formatMoney, formatPhone, initials, paiseToRupeesInput, rupeesToPaise } from "./format";

describe("money", () => {
  it("formats paise as rupees with Indian grouping", () => {
    expect(formatMoney(150000)).toBe("₹1,500");
    expect(formatMoney(1200000)).toBe("₹12,000");
    expect(formatMoney(149950)).toBe("₹1,499.50");
  });

  it("parses what people type into paise", () => {
    expect(rupeesToPaise("1500")).toBe(150000);
    expect(rupeesToPaise("₹1,499.50")).toBe(149950);
    expect(rupeesToPaise("0")).toBe(0);
  });

  it("rejects anything that is not a plain amount", () => {
    for (const bad of ["", "abc", "-5", "1.234", "1e3", "12.", ".5"]) {
      expect(rupeesToPaise(bad), bad).toBeNull();
    }
  });

  it("round-trips through the input box", () => {
    expect(paiseToRupeesInput(150000)).toBe("1500");
    expect(paiseToRupeesInput(149950)).toBe("1499.50");
    expect(paiseToRupeesInput(undefined)).toBe("");
  });
});

describe("text helpers", () => {
  it("formats dates without time zone drift", () => {
    expect(formatDate("2026-12-01")).toBe("1 Dec 2026");
    expect(formatDate("2027-01-31")).toBe("31 Jan 2027");
  });

  it("groups numbers by country", () => {
    expect(formatPhone("+919810642646")).toBe("+91 98106 42646");
    expect(formatPhone("+14155550123")).toBe("+1 415 555 0123");
  });

  it("builds initials", () => {
    expect(initials("Neel Kanth")).toBe("NK");
    expect(initials("rahul")).toBe("R");
    expect(initials("  ")).toBe("?");
  });

  it("pluralises durations", () => {
    expect(durationLabel(1)).toBe("1 month");
    expect(durationLabel(12)).toBe("12 months");
  });
});
