"use client";

import Link from "next/link";
import { useState } from "react";
import { LuCalendarPlus, LuReceipt, LuTicketPlus } from "react-icons/lu";
import { Button, Card, CardHeader, ErrorState, ListSkeleton } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { PAYMENT_MODE_LABEL } from "@/features/people/labels";
import { errorMessage } from "@/lib/api/errors";
import type { MembershipView, PersonDetail } from "@/lib/api/types";
import { formatDate, formatDateTime, formatMoney } from "@/lib/format";
import { ExtendModal } from "./ExtendModal";
import { useMemberships, usePayments } from "./hooks";
import { PaymentStatusBadge, PhaseBadge } from "./StatusBadges";

/** The member's memberships, newest first, with renew and extend. */
export function MembershipsCard({ person, onSell }: { person: PersonDetail; onSell: () => void }) {
  const { can } = useAuth();
  const { data, isPending, isError, error, refetch } = useMemberships(person.id);
  const [extending, setExtending] = useState<MembershipView | null>(null);
  const canSell = can("MEMBERSHIP_SELL");
  const canExtend = can("MEMBERSHIP_EXTEND");
  const renewing = (data?.length ?? 0) > 0;

  return (
    <Card>
      <CardHeader
        title="Membership"
        description="Plans bought, with dates worked out from the plan length."
        actions={
          canSell && (
            <Button size="sm" icon={<LuTicketPlus className="size-4" />} onClick={onSell}>
              {renewing ? "Renew" : "Sell membership"}
            </Button>
          )
        }
      />
      {isPending ? (
        <ListSkeleton rows={2} />
      ) : isError ? (
        <ErrorState message={errorMessage(error)} onRetry={() => void refetch()} />
      ) : data.length === 0 ? (
        <p className="text-sm text-muted">No membership yet.{canSell ? " Sell one to make the payment and start the dates." : ""}</p>
      ) : (
        <ul className="divide-y divide-line">
          {data.map((m) => (
            <li key={m.id} className="flex flex-wrap items-start justify-between gap-3 py-3.5 first:pt-0 last:pb-0">
              <div className="min-w-0 space-y-1">
                <p className="flex flex-wrap items-center gap-2 font-semibold">
                  {m.planName} <PhaseBadge phase={m.phase} />
                  {m.legacy && <span className="text-xs font-normal text-muted">imported</span>}
                </p>
                <p className="text-sm text-muted">
                  {formatDate(m.startDate)} to {formatDate(m.endDate)}
                  {m.phase === "ACTIVE" && ` · ${m.daysLeft} ${m.daysLeft === 1 ? "day" : "days"} left`}
                  {m.extendedDays > 0 && ` · extended ${m.extendedDays} days`}
                </p>
                {m.cancelReason && <p className="text-xs text-danger">{m.cancelReason}</p>}
              </div>
              <div className="flex shrink-0 flex-col items-end gap-2">
                {m.finalPaise !== undefined && (
                  <span className="text-sm font-semibold">
                    {formatMoney(m.finalPaise)}
                    {m.discountPaise ? <span className="ml-1 text-xs font-normal text-muted">(₹ {m.discountPaise / 100} off)</span> : null}
                  </span>
                )}
                <span className="flex items-center gap-3">
                  {m.paymentId && (
                    <Link href={`/payments/${m.paymentId}`} className="inline-flex items-center gap-1 text-xs font-semibold text-accent-ink hover:underline">
                      <LuReceipt className="size-3.5" /> {m.receiptNo ?? "Receipt"}
                    </Link>
                  )}
                  {canExtend && (m.phase === "ACTIVE" || m.phase === "UPCOMING") && (
                    <button type="button" onClick={() => setExtending(m)} className="inline-flex items-center gap-1 text-xs font-semibold text-muted hover:text-foreground">
                      <LuCalendarPlus className="size-3.5" /> Extend
                    </button>
                  )}
                </span>
              </div>
            </li>
          ))}
        </ul>
      )}
      <ExtendModal membership={extending} onClose={() => setExtending(null)} />
    </Card>
  );
}

/** Every payment taken from this person, with receipts. */
export function PaymentsCard({ person }: { person: PersonDetail }) {
  const { data, isPending, isError, error, refetch } = usePayments({ personId: person.id, size: 50 });
  return (
    <Card>
      <CardHeader title="Payments" description="Receipts for everything paid at the counter." />
      {isPending ? (
        <ListSkeleton rows={2} />
      ) : isError ? (
        <ErrorState message={errorMessage(error)} onRetry={() => void refetch()} />
      ) : data.content.length === 0 ? (
        <p className="text-sm text-muted">No payments yet.</p>
      ) : (
        <ul className="divide-y divide-line">
          {data.content.map((p) => (
            <li key={p.id} className="flex flex-wrap items-center justify-between gap-2 py-3 first:pt-0 last:pb-0">
              <div className="min-w-0">
                <Link href={`/payments/${p.id}`} className="font-semibold hover:text-accent-ink">
                  {p.receiptNo ?? "Imported payment"}
                </Link>
                <p className="text-xs text-muted">
                  {formatDateTime(p.paidAt)} · {PAYMENT_MODE_LABEL[p.mode]}
                  {p.collectedByName ? ` · by ${p.collectedByName}` : ""}
                  {!p.amountKnown ? " · amount estimated" : ""}
                </p>
              </div>
              <span className="flex items-center gap-3">
                <PaymentStatusBadge status={p.status} />
                <span className="text-sm font-semibold tabular-nums">{formatMoney(p.amountPaise)}</span>
              </span>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
