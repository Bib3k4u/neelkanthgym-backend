import type { BadgeTone } from "@/components/ui";
import type { NoticeKind, NoticeStatus } from "@/lib/api/website";

export const KIND_LABEL: Record<NoticeKind, string> = {
  INFO: "Announcement",
  CLOSURE: "Closure",
  HOLIDAY: "Holiday",
  OFFER: "Offer",
};

export const KIND_ORDER: NoticeKind[] = ["INFO", "CLOSURE", "HOLIDAY", "OFFER"];

export const STATUS_LABEL: Record<NoticeStatus, string> = {
  DRAFT: "Draft",
  SCHEDULED: "Scheduled",
  LIVE: "Live on website",
  ENDED: "Ended",
};

export const STATUS_TONE: Record<NoticeStatus, BadgeTone> = {
  DRAFT: "neutral",
  SCHEDULED: "info",
  LIVE: "success",
  ENDED: "warning",
};

/** "12 Mar 2026 to 15 Mar 2026", "From 12 Mar 2026" or "12 Mar 2026". */
export function noticeDates(startsOn: string, endsOn: string | undefined, fmt: (iso: string) => string): string {
  if (!endsOn) {
    return `From ${fmt(startsOn)}`;
  }
  return startsOn === endsOn ? fmt(startsOn) : `${fmt(startsOn)} to ${fmt(endsOn)}`;
}
