import { describe, expect, it } from "vitest";
import type { OfferedPlan } from "@/lib/api/types";
import { cleanPhone, endDate, isBlankRow, matchPlan, parseDate, parseTable, previewExpiry, tableToRows } from "./parse";

const plan = (name: string, durationMonths: number): OfferedPlan => ({ planId: name, name, durationMonths, amountPaise: 100000, effectiveFrom: "2026-01-01" });
const PLANS = [plan("Monthly", 1), plan("Quarterly", 3), plan("Annual", 12)];

describe("parseTable", () => {
  it("reads tab-separated cells pasted from Excel", () => {
    expect(parseTable("Asha\t9876543210\tQuarterly\n\nRavi\t9123456780\t1m\n")).toEqual([
      ["Asha", "9876543210", "Quarterly"],
      ["Ravi", "9123456780", "1m"],
    ]);
  });
  it("reads CSV with quotes and commas inside cells", () => {
    expect(parseTable('name,phone\n"Sharma, Asha",9876543210\r\n')).toEqual([
      ["name", "phone"],
      ["Sharma, Asha", "9876543210"],
    ]);
  });
  it("reads semicolon CSV", () => {
    expect(parseTable("a;b;c")).toEqual([["a", "b", "c"]]);
  });
});

describe("tableToRows", () => {
  it("assumes the grid order without a header", () => {
    const [row] = tableToRows([["Asha", "9876543210", "3 months", "1/12/2026", "Ravi Kumar", "UPI", "1500"]]);
    expect(row).toEqual({ name: "Asha", phone: "9876543210", plan: "3 months", startDate: "1/12/2026", collectedBy: "Ravi Kumar", paymentMode: "UPI", amount: "1500" });
  });
  it("follows a header row in any order", () => {
    const rows = tableToRows([["Mobile", "Member Name", "Mode"], ["9876543210", "Asha", "cash"]]);
    expect(rows).toHaveLength(1);
    expect(rows[0]).toMatchObject({ name: "Asha", phone: "9876543210", paymentMode: "cash", plan: "" });
  });
});

describe("parseDate", () => {
  it.each([
    ["2026-12-01", "2026-12-01"],
    ["1/12/2026", "2026-12-01"],
    ["01-12-2026", "2026-12-01"],
    ["1.12.26", "2026-12-01"],
    ["1 Dec 2026", "2026-12-01"],
    ["1-Dec-2026", "2026-12-01"],
    ["29/02/2028", "2028-02-29"],
  ])("%s", (input, iso) => expect(parseDate(input)).toBe(iso));
  it.each(["31/02/2026", "13/13/2026", "tomorrow", "", "2026-02-30"])("rejects %s", (input) => expect(parseDate(input)).toBeNull());
});

describe("endDate", () => {
  it("is the day before the same date months later", () => {
    expect(endDate("2026-12-01", 3)).toBe("2027-02-28");
    expect(endDate("2026-12-16", 12)).toBe("2027-12-15");
  });
  it("clamps month ends", () => {
    expect(endDate("2026-01-31", 1)).toBe("2026-02-27");
  });
});

describe("matchPlan and previewExpiry", () => {
  it("matches by name or length", () => {
    expect(matchPlan("quarterly", PLANS)?.name).toBe("Quarterly");
    expect(matchPlan("3m", PLANS)?.name).toBe("Quarterly");
    expect(matchPlan("1 year", PLANS)?.name).toBe("Annual");
    expect(matchPlan("12", PLANS)?.name).toBe("Annual");
    expect(matchPlan("7 months", PLANS)).toBeNull();
    expect(matchPlan("", PLANS)).toBeNull();
  });
  it("is ambiguous when two plans share a length", () => {
    expect(matchPlan("3 months", [plan("A", 3), plan("B", 3)])).toBeNull();
  });
  it("previews the expiry once plan and date are readable", () => {
    const row = { name: "", phone: "", plan: "3m", startDate: "1/12/2026", collectedBy: "", paymentMode: "", amount: "" };
    expect(previewExpiry(row, PLANS)).toBe("2027-02-28");
    expect(previewExpiry({ ...row, startDate: "soon" }, PLANS)).toBeNull();
  });
});

describe("isBlankRow", () => {
  it("ignores defaults copied from the row above", () => {
    expect(isBlankRow({ name: "", phone: "", plan: "3m", startDate: "1/1/2026", collectedBy: "x", paymentMode: "cash", amount: "" })).toBe(true);
    expect(isBlankRow({ name: "A", phone: "", plan: "", startDate: "", collectedBy: "", paymentMode: "", amount: "" })).toBe(false);
  });
});

describe("cleanPhone", () => {
  it.each([
    ["9810000003", "9810000003"],
    ["+91 98100 00003", "9810000003"],
    ["098100-00003", "9810000003"],
    ["91-9810000003", "9810000003"],
    ["98100abc00003", "9810000003"],
    ["98100000031234", "9810000003"],
    ["", ""],
  ])("%s", (input, out) => expect(cleanPhone(input)).toBe(out));
});
