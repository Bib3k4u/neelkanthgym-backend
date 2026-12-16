import { Badge, type BadgeTone } from "@/components/ui/Badge";
import type { MembershipPhase, PaymentStatus } from "@/lib/api/types";

const PHASE: Record<MembershipPhase, { label: string; tone: BadgeTone }> = {
  ACTIVE: { label: "Active", tone: "success" },
  UPCOMING: { label: "Starts later", tone: "info" },
  EXPIRED: { label: "Expired", tone: "neutral" },
  CANCELLED: { label: "Cancelled", tone: "danger" },
};

export function PhaseBadge({ phase }: { phase: MembershipPhase }) {
  const { label, tone } = PHASE[phase];
  return <Badge tone={tone}>{label}</Badge>;
}

const PAYMENT: Record<PaymentStatus, { label: string; tone: BadgeTone }> = {
  PAID: { label: "Paid", tone: "success" },
  VOIDED: { label: "Voided", tone: "danger" },
  REVERSAL: { label: "Reversal", tone: "warning" },
};

export function PaymentStatusBadge({ status }: { status: PaymentStatus }) {
  const { label, tone } = PAYMENT[status];
  return <Badge tone={tone}>{label}</Badge>;
}
