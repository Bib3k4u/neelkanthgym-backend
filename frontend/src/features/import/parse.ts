import type { ImportRowInput, OfferedPlan } from "@/lib/api/types";

/** The grid's columns, in the order they are typed and pasted. */
export const COLUMNS = ["name", "phone", "plan", "startDate", "collectedBy", "paymentMode", "amount"] as const;
export type Column = (typeof COLUMNS)[number];
export const MAX_ROWS = 500;

export const emptyRow = (): ImportRowInput => ({ name: "", phone: "", plan: "", startDate: "", collectedBy: "", paymentMode: "", amount: "" });

/** A row nobody has typed into: the defaults copied from the row above do not count. */
export const isBlankRow = (r: ImportRowInput) => r.name.trim() === "" && r.phone.trim() === "" && r.amount.trim() === "";

/** Splits pasted or uploaded text into cells. Handles Excel (tabs) and CSV (commas or semicolons, with quotes). */
export function parseTable(text: string): string[][] {
  const clean = text.replace(/^﻿/, "");
  const firstLine = clean.split(/\r?\n/, 1)[0] ?? "";
  const delimiter = firstLine.includes("\t") ? "\t" : countOf(firstLine, ";") > countOf(firstLine, ",") ? ";" : ",";
  const rows: string[][] = [];
  let row: string[] = [];
  let cell = "";
  let quoted = false;
  for (let i = 0; i < clean.length; i++) {
    const ch = clean[i];
    if (quoted) {
      if (ch === '"' && clean[i + 1] === '"') {
        cell += '"';
        i++;
      } else if (ch === '"') {
        quoted = false;
      } else {
        cell += ch;
      }
    } else if (ch === '"' && cell === "") {
      quoted = true;
    } else if (ch === delimiter) {
      row.push(cell.trim());
      cell = "";
    } else if (ch === "\n" || ch === "\r") {
      if (ch === "\r" && clean[i + 1] === "\n") {
        i++;
      }
      row.push(cell.trim());
      rows.push(row);
      row = [];
      cell = "";
    } else {
      cell += ch;
    }
  }
  if (cell !== "" || row.length > 0) {
    row.push(cell.trim());
    rows.push(row);
  }
  return rows.filter((r) => r.some((c) => c !== ""));
}

const countOf = (s: string, ch: string) => s.split(ch).length - 1;

const HEADER_ALIASES: Record<Column, string[]> = {
  name: ["name", "fullname", "membername", "member"],
  phone: ["phone", "mobile", "phoneno", "phonenumber", "mobileno", "mobilenumber", "contact"],
  plan: ["plan", "planname", "membership", "package", "duration"],
  startDate: ["startdate", "start", "planstart", "planstartdate", "joiningdate", "joindate", "joined", "date", "from"],
  collectedBy: ["collectedby", "collector", "receivedby", "takenby", "staff"],
  paymentMode: ["paymentmode", "mode", "payment", "paidby", "paidvia", "paymentmethod", "method"],
  amount: ["amount", "paid", "amountpaid", "fee", "fees", "price"],
};

const squash = (s: string) => s.toLowerCase().replace(/[^a-z0-9]/g, "");

/** Turns parsed cells into rows. A header line (anything with "name" and "phone") sets the column order; otherwise the grid's order is assumed. */
export function tableToRows(table: string[][]): ImportRowInput[] {
  const first = table[0] ?? [];
  const heads = first.map(squash);
  const looksLikeHeader = heads.some((h) => HEADER_ALIASES.name.includes(h)) && heads.some((h) => HEADER_ALIASES.phone.includes(h));
  const order: (Column | null)[] = looksLikeHeader
    ? heads.map((h) => COLUMNS.find((c) => HEADER_ALIASES[c].includes(h)) ?? null)
    : [...COLUMNS];
  return (looksLikeHeader ? table.slice(1) : table).map((cells) => {
    const row = emptyRow();
    cells.forEach((value, i) => {
      const column = order[i];
      if (column) {
        row[column] = value;
      }
    });
    return row;
  });
}

const MONTHS = ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"];

function validDate(y: number, m: number, d: number): string | null {
  const date = new Date(Date.UTC(y, m - 1, d));
  if (date.getUTCFullYear() !== y || date.getUTCMonth() !== m - 1 || date.getUTCDate() !== d) {
    return null;
  }
  return date.toISOString().slice(0, 10);
}

/** Reads the same date spellings the server does and returns yyyy-mm-dd, or null when it is not a real date. */
export function parseDate(text: string): string | null {
  const t = text.trim();
  let m = /^(\d{4})-(\d{1,2})-(\d{1,2})$/.exec(t);
  if (m) {
    return validDate(Number(m[1]), Number(m[2]), Number(m[3]));
  }
  m = /^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4}|\d{2})$/.exec(t);
  if (m) {
    const year = m[3]!.length === 2 ? 2000 + Number(m[3]) : Number(m[3]);
    return validDate(year, Number(m[2]), Number(m[1]));
  }
  m = /^(\d{1,2})[ -]([A-Za-z]{3})[A-Za-z]*[ -](\d{4})$/.exec(t);
  if (m) {
    const month = MONTHS.indexOf(m[2]!.toLowerCase()) + 1;
    return month > 0 ? validDate(Number(m[3]), month, Number(m[1])) : null;
  }
  return null;
}

/** Last day covered by a plan: start + months - 1 day, with month ends clamped like the server (31 Jan + 1 month = 28 Feb). */
export function endDate(startIso: string, months: number): string {
  const [y = 1970, mo = 1, d = 1] = startIso.split("-").map(Number);
  const target = new Date(Date.UTC(y, mo - 1 + months, 1));
  const lastOfTarget = new Date(Date.UTC(target.getUTCFullYear(), target.getUTCMonth() + 1, 0)).getUTCDate();
  return new Date(Date.UTC(target.getUTCFullYear(), target.getUTCMonth(), Math.min(d, lastOfTarget) - 1)).toISOString().slice(0, 10);
}

const WORD_MONTHS: Record<string, number> = {
  monthly: 1, quarterly: 3, halfyearly: 6, halfyear: 6, semiannual: 6, yearly: 12, annual: 12, annually: 12,
  onemonth: 1, threemonths: 3, sixmonths: 6, twelvemonths: 12, oneyear: 12,
};

/** Months a label like "3 months", "3m", "quarterly" or "1 year" stands for. Mirrors the server's matcher. */
export function monthsIn(text: string): number | null {
  const lower = text.toLowerCase().trim().replace(/[-_/]+/g, " ").replace(/\s+/g, " ");
  const word = WORD_MONTHS[lower.replace(/ /g, "")];
  if (word) {
    return word;
  }
  const months = /(\d{1,2})\s*(?:m|mo|mon|mos|mnth|mnths|month|months)\b/.exec(lower);
  if (months) {
    return Number(months[1]);
  }
  const years = /(\d{1,2})\s*(?:y|yr|yrs|year|years)\b/.exec(lower);
  if (years) {
    return Number(years[1]) * 12;
  }
  return /^\d{1,2}$/.test(lower) ? Number(lower) : null;
}

/** The plan a typed label means, or null when it is unknown or could be several. */
export function matchPlan(text: string, plans: OfferedPlan[]): OfferedPlan | null {
  if (text.trim() === "") {
    return null;
  }
  const key = squash(text);
  const named = plans.find((p) => squash(p.name) === key);
  if (named) {
    return named;
  }
  const months = monthsIn(text);
  const sameLength = months === null ? [] : plans.filter((p) => p.durationMonths === months);
  return sameLength.length === 1 ? (sameLength[0] ?? null) : null;
}

/** The expiry date to show while typing, or null while the plan or date cannot be read yet. */
export function previewExpiry(row: ImportRowInput, plans: OfferedPlan[]): string | null {
  const plan = matchPlan(row.plan, plans);
  const start = parseDate(row.startDate);
  return plan && start ? endDate(start, plan.durationMonths) : null;
}

const MODE_WORDS: Record<string, string> = {
  cash: "Cash", upi: "UPI", gpay: "UPI", googlepay: "UPI", phonepe: "UPI", paytm: "UPI", bhim: "UPI", online: "UPI",
  card: "Card", creditcard: "Card", debitcard: "Card", pos: "Card",
  bank: "Bank transfer", banktransfer: "Bank transfer", neft: "Bank transfer", imps: "Bank transfer", rtgs: "Bank transfer", cheque: "Bank transfer", check: "Bank transfer",
  other: "Other",
};
export const MODE_CHOICES = ["Cash", "UPI", "Card", "Bank transfer", "Other"];

/** "gpay" becomes "UPI" so the dropdown shows it; anything unrecognised is kept as typed for the server to report. */
export function canonicalMode(text: string): string {
  return MODE_WORDS[squash(text)] ?? text.trim();
}

/** Keeps only the 10 digits of an Indian mobile number: "+91 98100-00003" and "098100 00003" both become 9810000003. */
export function cleanPhone(text: string): string {
  let digits = text.replace(/\D/g, "");
  if (digits.length === 12 && digits.startsWith("91")) {
    digits = digits.slice(2);
  } else if (digits.length === 11 && digits.startsWith("0")) {
    digits = digits.slice(1);
  }
  return digits.slice(0, 10);
}

export const NAME_MAX = 50;
