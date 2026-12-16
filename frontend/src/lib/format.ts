import { parsePhoneNumberFromString } from "libphonenumber-js";

/** Display helpers. The backend stores money as integer paise and phones as E.164. */

const inrWhole = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 0 });
const inrExact = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", minimumFractionDigits: 2 });

/** Whole rupees show without decimals ("₹1,500"); anything else always shows paise ("₹1,499.50"). */
export function formatMoney(paise: number): string {
  return (paise % 100 === 0 ? inrWhole : inrExact).format(paise / 100);
}

/** Parses what a person types in a rupee box ("1500", "1,500.50") into paise. Null when invalid. */
export function rupeesToPaise(input: string): number | null {
  const cleaned = input.replace(/[,\s₹]/g, "");
  if (!/^\d+(\.\d{1,2})?$/.test(cleaned)) {
    return null;
  }
  return Math.round(Number(cleaned) * 100);
}

/** The API refuses anything above ₹1,00,000 for a price or fee. */
export const MAX_PAISE = 10_000_000;

export function paiseToRupeesInput(paise: number | undefined): string {
  if (paise === undefined) {
    return "";
  }
  const rupees = paise / 100;
  return Number.isInteger(rupees) ? String(rupees) : rupees.toFixed(2);
}

const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

/** "2026-12-15" -> "15 Dec 2026". Parsed by hand so the time zone can never shift the day. */
export function formatDate(isoDate: string): string {
  const [y, m, d] = isoDate.split("-").map(Number);
  if (!y || !m || !d) {
    return isoDate;
  }
  return `${d} ${MONTHS[m - 1]} ${y}`;
}

const dateTime = new Intl.DateTimeFormat("en-IN", {
  day: "numeric",
  month: "short",
  year: "numeric",
  hour: "numeric",
  minute: "2-digit",
  timeZone: "Asia/Kolkata",
});

export function formatDateTime(iso: string): string {
  return dateTime.format(new Date(iso));
}

/** "+919810642646" -> "+91 98106 42646"; other countries use their own grouping ("+971 50 123 4567"). */
export function formatPhone(e164?: string): string {
  if (!e164) {
    return "No phone";
  }
  return parsePhoneNumberFromString(e164)?.formatInternational() ?? e164;
}

export function initials(name: string): string {
  const parts = name.trim().split(/[\s._-]+/).filter(Boolean);
  const first = parts[0]?.[0] ?? "?";
  const last = parts.length > 1 ? (parts[parts.length - 1]?.[0] ?? "") : "";
  return (first + last).toUpperCase();
}

export function durationLabel(months: number): string {
  return months === 1 ? "1 month" : `${months} months`;
}

/** Today as yyyy-mm-dd in India (what the backend treats as "today"). */
export function todayIso(): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Kolkata" }).format(new Date());
}

/** "2026-12-16" plus 7 days = "2026-12-23". Done in UTC so the time zone can never shift the day. */
export function addDaysIso(isoDate: string, days: number): string {
  const [y, m, d] = isoDate.split("-").map(Number);
  const date = new Date(Date.UTC(y ?? 1970, (m ?? 1) - 1, (d ?? 1) + days));
  return date.toISOString().slice(0, 10);
}
