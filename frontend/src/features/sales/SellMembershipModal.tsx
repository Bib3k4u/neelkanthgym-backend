"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { Button, FormError, Modal, MoneyField, SelectField, Spinner, Switch, TextField, useToast } from "@/components/ui";
import { useAuth, useCurrentUser } from "@/features/auth/AuthProvider";
import { ALL_PAYMENT_MODES, PAYMENT_MODE_LABEL } from "@/features/people/labels";
import { useLocationPricing } from "@/features/plans/hooks";
import { errorMessage } from "@/lib/api/errors";
import type { PaymentMode, PersonDetail } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { formatDate, formatMoney, rupeesToPaise } from "@/lib/format";
import { useSaleQuote, useSell } from "./hooks";

const schema = z.object({
  planId: z.string().min(1, "Choose a plan"),
  startDate: z.string(),
  discount: z.string().trim(),
  discountReason: z.string().trim().max(300),
  waiveJoiningFee: z.boolean(),
  waiverReason: z.string().trim().max(300),
  paymentMode: z.enum(["CASH", "UPI", "CARD", "BANK_TRANSFER", "OTHER"]),
  paymentReference: z.string().trim().max(80),
});
type Values = z.infer<typeof schema>;
const FIELDS = ["planId", "startDate", "discount", "discountReason", "waiveJoiningFee", "waiverReason", "paymentMode", "paymentReference"] as const;

/** Sell or renew a membership and take the payment in one step. The total always comes from the server. */
export function SellMembershipModal({ open, onClose, person }: { open: boolean; onClose: () => void; person: PersonDetail }) {
  return open ? <SellDialog onClose={onClose} person={person} /> : null;
}

function SellDialog({ onClose, person }: { onClose: () => void; person: PersonDetail }) {
  const toast = useToast();
  const router = useRouter();
  const user = useCurrentUser();
  const { can } = useAuth();
  const canDiscount = can("DISCOUNT_APPLY");
  const pricing = useLocationPricing(person.locationId);
  const sell = useSell(person.id);
  const [formError, setFormError] = useState<string | null>(null);

  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: {
      planId: "",
      startDate: "",
      discount: "",
      discountReason: "",
      waiveJoiningFee: false,
      waiverReason: "",
      paymentMode: "CASH",
      paymentReference: "",
    },
  });
  const [planId, startDate, discountText, waive, mode] = useWatch({
    control,
    name: ["planId", "startDate", "discount", "waiveJoiningFee", "paymentMode"],
  });

  const quote = useSaleQuote(person.id, planId, startDate);
  const q = quote.data;
  const discountPaise = discountText === "" ? 0 : (rupeesToPaise(discountText) ?? 0);
  const joining = q ? (waive ? 0 : q.joiningFeePaise) : 0;
  const total = q ? Math.max(0, q.listPricePaise - discountPaise + joining) : 0;
  const plans = pricing.data?.plans ?? [];

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    if (!q) {
      setError("planId", { message: "Choose a plan first" });
      return;
    }
    const discount = v.discount === "" ? 0 : rupeesToPaise(v.discount);
    if (discount === null) {
      setError("discount", { message: "Enter an amount like 100" });
      return;
    }
    if (discount > 0 && v.discountReason === "") {
      setError("discountReason", { message: "Give a reason for the discount" });
      return;
    }
    if (discount > q.maxDiscountPaise) {
      setError("discount", { message: `You can discount up to ${formatMoney(q.maxDiscountPaise)}` });
      return;
    }
    if (v.waiveJoiningFee && v.waiverReason === "") {
      setError("waiverReason", { message: "Give a reason for waiving the fee" });
      return;
    }
    try {
      const result = await sell.mutateAsync({
        planId: v.planId,
        startDate: v.startDate === "" ? undefined : v.startDate,
        discountPaise: discount > 0 ? discount : undefined,
        discountReason: discount > 0 ? v.discountReason : undefined,
        waiveJoiningFee: v.waiveJoiningFee || undefined,
        joiningFeeWaiverReason: v.waiveJoiningFee ? v.waiverReason : undefined,
        paymentMode: v.paymentMode as PaymentMode,
        paymentReference: v.paymentReference === "" ? undefined : v.paymentReference,
        expectedTotalPaise: total,
      });
      toast.success(`Membership sold · receipt ${result.receiptNo}`);
      onClose();
      router.push(`/payments/${result.paymentId}`);
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS, { discountPaise: "discount", planId: "planId" }));
    }
  });

  const renewing = person.standing === "ACTIVE" || person.standing === "EXPIRED";

  return (
    <Modal
      open
      onClose={onClose}
      title={renewing ? "Renew membership" : "Sell membership"}
      description={`${person.fullName}. Prices include GST and are set for this location.`}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={sell.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="sell-form" loading={sell.isPending} disabled={!q}>
            {q ? `Collect ${formatMoney(total)}` : "Collect payment"}
          </Button>
        </>
      }
    >
      <form id="sell-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        {pricing.isPending ? (
          <Spinner />
        ) : plans.length === 0 ? (
          <FormError toast={false} message="No plan is on sale at this location yet. Set prices under Plans & pricing first." />
        ) : (
          <SelectField label="Plan" required error={errors.planId?.message} {...register("planId")}>
            <option value="">Choose a plan</option>
            {plans.map((p) => (
              <option key={p.planId} value={p.planId}>
                {p.name} · {formatMoney(p.amountPaise)}
              </option>
            ))}
          </SelectField>
        )}

        {planId !== "" && (
          <TextField
            label="Starts on"
            type="date"
            hint={
              q
                ? q.hasCurrentMembership
                  ? `Their current plan runs until ${formatDate(q.currentEndDate ?? q.startDate)}, so this one starts the next day. Leave empty to use ${formatDate(q.startDate)}.`
                  : `Leave empty to start ${startDate === "" ? "today" : formatDate(q.startDate)}. Pick an earlier date for someone who joined before.`
                : undefined
            }
            error={errors.startDate?.message}
            {...register("startDate")}
          />
        )}
        {quote.isError && planId !== "" && <FormError message={errorMessage(quote.error)} />}

        {q && (
          <>
            {canDiscount && (
              <div className="grid gap-5 sm:grid-cols-2">
                <MoneyField
                  label="Discount"
                  hint={q.maxDiscountPaise > 0 ? `Up to ${formatMoney(q.maxDiscountPaise)} for you` : undefined}
                  error={errors.discount?.message}
                  {...register("discount")}
                />
                {discountPaise > 0 && <TextField label="Reason for discount" required error={errors.discountReason?.message} {...register("discountReason")} />}
              </div>
            )}
            {canDiscount && q.firstMembership && q.joiningFeePaise > 0 && (
              <div className="space-y-4">
                <Controller
                  name="waiveJoiningFee"
                  control={control}
                  render={({ field }) => (
                    <Switch checked={field.value} onChange={field.onChange} label="Waive the joining fee" description={`${formatMoney(q.joiningFeePaise)} is charged to new members.`} />
                  )}
                />
                {waive && <TextField label="Reason for waiving" required error={errors.waiverReason?.message} {...register("waiverReason")} />}
              </div>
            )}

            <dl className="space-y-2 rounded-xl border border-line bg-foreground/[0.03] p-4 text-sm">
              <Row label={`${q.planName} (${q.durationMonths} ${q.durationMonths === 1 ? "month" : "months"})`} value={formatMoney(q.listPricePaise)} />
              {discountPaise > 0 && <Row label="Discount" value={`− ${formatMoney(discountPaise)}`} />}
              {q.firstMembership && q.joiningFeePaise > 0 && <Row label="Joining fee" value={waive ? "Waived" : formatMoney(q.joiningFeePaise)} />}
              <Row label="Runs" value={`${formatDate(q.startDate)} to ${formatDate(q.endDate)}`} muted />
              <div className="flex items-center justify-between border-t border-line pt-3 text-base font-bold">
                <dt>Total to collect</dt>
                <dd>{formatMoney(total)}</dd>
              </div>
            </dl>

            <div className="grid gap-5 sm:grid-cols-2">
              <SelectField label="Paid by" required error={errors.paymentMode?.message} {...register("paymentMode")}>
                {ALL_PAYMENT_MODES.map((m) => (
                  <option key={m} value={m}>
                    {PAYMENT_MODE_LABEL[m]}
                  </option>
                ))}
              </SelectField>
              {mode !== "CASH" && <TextField label="Reference" hint="UPI or transaction id (optional)" autoComplete="off" error={errors.paymentReference?.message} {...register("paymentReference")} />}
            </div>
            <p className="text-xs text-muted">Collected by {user.fullName ?? user.username}. This is recorded automatically.</p>
          </>
        )}
      </form>
    </Modal>
  );
}

function Row({ label, value, muted }: { label: string; value: string; muted?: boolean }) {
  return (
    <div className={`flex items-center justify-between gap-4 ${muted ? "text-muted" : ""}`}>
      <dt>{label}</dt>
      <dd className="text-right font-semibold">{value}</dd>
    </div>
  );
}
