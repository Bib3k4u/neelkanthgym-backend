"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { LuBan, LuMessageCircle, LuPrinter } from "react-icons/lu";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { Button, Card, ErrorState, FormError, ListSkeleton, Modal, PageHeader, TextareaField, useToast } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { PAYMENT_MODE_LABEL } from "@/features/people/labels";
import { useReceipt, useVoidPayment } from "@/features/sales/hooks";
import { PaymentStatusBadge } from "@/features/sales/StatusBadges";
import { errorMessage, isApiError } from "@/lib/api/errors";
import type { ReceiptDetail } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { formatDate, formatDateTime, formatMoney, formatPhone } from "@/lib/format";

export default function ReceiptPage() {
  const { id } = useParams<{ id: string }>();
  const { data, isPending, isError, error, refetch } = useReceipt(id);

  if (isPending) {
    return (
      <Card>
        <ListSkeleton rows={4} />
      </Card>
    );
  }
  if (isError) {
    const notFound = isApiError(error) && (error.status === 404 || error.status === 403);
    return (
      <>
        <PageHeader title="Receipt" backHref="/payments" backLabel="All payments" />
        <Card>
          <ErrorState message={notFound ? "This payment does not exist or is not at your location." : errorMessage(error)} onRetry={notFound ? undefined : () => void refetch()} />
        </Card>
      </>
    );
  }
  return <ReceiptView receipt={data} />;
}

function ReceiptView({ receipt }: { receipt: ReceiptDetail }) {
  const { can } = useAuth();
  const [voiding, setVoiding] = useState(false);
  const p = receipt.payment;
  const isReversal = p.status === "REVERSAL";
  const canVoid = can("PAYMENT_VOID") && p.status === "PAID";
  const amount = formatMoney(Math.abs(p.amountPaise));

  const whatsappText = encodeURIComponent(
    [
      `${receipt.gymName}, ${receipt.locationName}`,
      p.receiptNo ? `Receipt ${p.receiptNo}` : "Payment receipt",
      `${p.personName}`,
      receipt.planName ? `${receipt.planName}: ${receipt.startDate ? formatDate(receipt.startDate) : ""} to ${receipt.endDate ? formatDate(receipt.endDate) : ""}` : "",
      `${isReversal ? "Refunded" : "Paid"} ${amount} by ${PAYMENT_MODE_LABEL[p.mode]} (inclusive of all taxes)`,
      "Thank you!",
    ]
      .filter(Boolean)
      .join("\n"),
  );
  const whatsappHref = `https://wa.me/${p.personPhone.replace(/\D/g, "")}?text=${whatsappText}`;

  return (
    <>
      <div className="print:hidden">
        <PageHeader
          title={isReversal ? "Reversal" : "Receipt"}
          backHref="/payments"
          backLabel="All payments"
          description={<PaymentStatusBadge status={p.status} />}
          actions={
            <>
              <a href={whatsappHref} target="_blank" rel="noreferrer" className="inline-flex h-11 items-center gap-2 rounded-full border border-line bg-glass px-5 text-sm font-semibold transition hover:border-foreground/30">
                <LuMessageCircle className="size-4" /> WhatsApp
              </a>
              <Button variant="secondary" icon={<LuPrinter className="size-4" />} onClick={() => window.print()}>
                Print
              </Button>
              {canVoid && (
                <Button variant="dangerSoft" icon={<LuBan className="size-4" />} onClick={() => setVoiding(true)}>
                  Void payment
                </Button>
              )}
            </>
          }
        />
      </div>

      <Card className="mx-auto max-w-2xl print:max-w-none print:border-0 print:bg-white print:text-black print:shadow-none">
        <div className="flex flex-wrap items-start justify-between gap-4 border-b border-line pb-5 print:border-black/20">
          <div>
            <p className="font-heading text-3xl leading-none font-semibold uppercase">{receipt.gymName}</p>
            <p className="mt-2 text-sm text-muted print:text-black/70">
              {receipt.locationName}
              {receipt.locationAddress && <span className="block">{receipt.locationAddress}</span>}
              {receipt.locationPhone && <span className="block">{formatPhone(receipt.locationPhone)}</span>}
            </p>
          </div>
          <div className="text-sm sm:text-right">
            <p className="text-xs font-semibold tracking-wider text-muted uppercase print:text-black/60">{isReversal ? "Reversal" : "Receipt"}</p>
            <p className="text-lg font-bold">{p.receiptNo ?? "Imported"}</p>
            <p className="text-muted print:text-black/70">{formatDateTime(p.paidAt)}</p>
          </div>
        </div>

        {p.status === "VOIDED" && (
          <p className="mt-5 rounded-xl border border-danger/40 bg-danger/10 px-4 py-3 text-sm font-semibold text-danger print:border-black print:text-black">
            VOIDED{receipt.voidedAt ? ` on ${formatDateTime(receipt.voidedAt)}` : ""}
            {receipt.voidedByName ? ` by ${receipt.voidedByName}` : ""}. Reason: {receipt.voidReason}
            {receipt.reversalReceiptNo ? ` (reversal ${receipt.reversalReceiptNo})` : ""}
          </p>
        )}
        {isReversal && (
          <p className="mt-5 rounded-xl border border-warning/40 bg-warning/10 px-4 py-3 text-sm font-semibold text-warning print:border-black print:text-black">
            Reverses {receipt.reversedReceiptNo ?? "an earlier payment"}. {p.voidReason}
          </p>
        )}

        <dl className="mt-5 grid gap-4 text-sm sm:grid-cols-2">
          <Item label="Member">
            <Link href={`/members/${p.personId}`} className="font-semibold hover:text-accent-ink print:no-underline">
              {p.personName}
            </Link>
            <span className="block text-muted print:text-black/70">{formatPhone(p.personPhone)}</span>
          </Item>
          <Item label="Paid by">
            {PAYMENT_MODE_LABEL[p.mode]}
            {p.reference && <span className="block text-muted print:text-black/70">Ref {p.reference}</span>}
          </Item>
          {receipt.planName && (
            <Item label="Plan">
              {receipt.planName}
              {receipt.startDate && receipt.endDate && (
                <span className="block text-muted print:text-black/70">
                  {formatDate(receipt.startDate)} to {formatDate(receipt.endDate)}
                </span>
              )}
            </Item>
          )}
          <Item label="Collected by">{p.collectedByName ?? "Not recorded"}</Item>
        </dl>

        <div className="mt-6 space-y-2 border-t border-line pt-5 text-sm print:border-black/20">
          {receipt.listPricePaise !== undefined && receipt.listPricePaise !== null && !isReversal && (
            <>
              <Line label={receipt.planName ?? "Membership"} value={formatMoney(receipt.listPricePaise)} />
              {!!receipt.discountPaise && <Line label={`Discount${receipt.discountReason ? ` (${receipt.discountReason})` : ""}`} value={`− ${formatMoney(receipt.discountPaise)}`} />}
              {!!receipt.joiningFeePaise && <Line label="Joining fee" value={formatMoney(receipt.joiningFeePaise)} />}
            </>
          )}
          {!receipt.planName && !isReversal && p.type === "TRIAL" && <Line label="Day pass" value={formatMoney(p.amountPaise)} />}
          <div className="flex items-center justify-between border-t border-line pt-3 text-lg font-bold print:border-black/20">
            <span>{isReversal ? "Amount reversed" : "Total paid"}</span>
            <span>{isReversal ? `− ${amount}` : amount}</span>
          </div>
          {!p.amountKnown && <p className="text-xs text-muted print:text-black/70">The amount on this imported payment is an estimate from the plan price.</p>}
          <p className="pt-2 text-xs text-muted print:text-black/70">Amount is inclusive of all applicable taxes. This is a receipt, not a tax invoice.</p>
        </div>
      </Card>

      {voiding && <VoidModal receipt={receipt} onClose={() => setVoiding(false)} />}
    </>
  );
}

function Item({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div>
      <dt className="text-xs font-semibold tracking-wider text-muted uppercase print:text-black/60">{label}</dt>
      <dd className="mt-1.5 font-medium">{children}</dd>
    </div>
  );
}

function Line({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center justify-between gap-4">
      <span>{label}</span>
      <span className="font-semibold">{value}</span>
    </div>
  );
}

const voidSchema = z.object({ reason: z.string().trim().min(3, "Give a reason (at least 3 characters)").max(300) });

function VoidModal({ receipt, onClose }: { receipt: ReceiptDetail; onClose: () => void }) {
  const toast = useToast();
  const voidIt = useVoidPayment(receipt.payment.id);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<z.infer<typeof voidSchema>>({ resolver: zodResolver(voidSchema), defaultValues: { reason: "" } });

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    try {
      await voidIt.mutateAsync(v.reason);
      toast.success("Payment voided");
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ["reason"]));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Void this payment?"
      description={`${receipt.payment.receiptNo ?? "This payment"} for ${formatMoney(receipt.payment.amountPaise)} is reversed with its own receipt number. ${receipt.membershipId ? "The membership it bought is cancelled." : ""} Enter the correct payment again if needed.`}
      size="sm"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={voidIt.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="void-form" variant="danger" loading={voidIt.isPending}>
            Void payment
          </Button>
        </>
      }
    >
      <form id="void-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <TextareaField label="Reason" required rows={3} error={errors.reason?.message} {...register("reason")} />
      </form>
    </Modal>
  );
}
