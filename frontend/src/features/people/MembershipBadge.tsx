import { Badge, type BadgeTone } from "@/components/ui/Badge";
import type { MembershipStanding } from "@/lib/api/types";

export const EXPIRING_DAYS = 7;

/** "Active · 12 days left", "Expiring in 3 days", "Expired 5 days ago" or "No plan yet": the one place this wording lives. */
export function standingLabel(standing: MembershipStanding | undefined, daysLeft: number | undefined): { text: string; tone: BadgeTone } {
  if (standing === "ACTIVE" && daysLeft !== undefined) {
    if (daysLeft === 0) {
      return { text: "Expires today", tone: "warning" };
    }
    if (daysLeft <= EXPIRING_DAYS) {
      return { text: `Expiring in ${daysLeft} ${daysLeft === 1 ? "day" : "days"}`, tone: "warning" };
    }
    return { text: `Active · ${daysLeft} days left`, tone: "success" };
  }
  if (standing === "EXPIRED" && daysLeft !== undefined) {
    const ago = -daysLeft;
    return { text: `Expired ${ago === 1 ? "yesterday" : `${ago} days ago`}`, tone: "danger" };
  }
  return { text: "No plan yet", tone: "neutral" };
}

export function MembershipBadge({ standing, daysLeft }: { standing?: MembershipStanding; daysLeft?: number }) {
  const { text, tone } = standingLabel(standing, daysLeft);
  return <Badge tone={tone}>{text}</Badge>;
}
