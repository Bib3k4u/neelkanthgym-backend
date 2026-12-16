"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { Button, FormError, Modal, MoneyField, Skeleton, Switch, TextField, useToast } from "@/components/ui";
import type { Plan, PlanLocationPricing } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { durationLabel, formatDate, formatMoney, MAX_PAISE, paiseToRupeesInput, rupeesToPaise, todayIso } from "@/lib/format";
import { usePriceHistory, useSetPlanLocation } from "./hooks";

const schema = z.object({
  available: z.boolean(),
  amount: z.string().trim(),
  effectiveFrom: z.string(),
});
type Values = z.infer<typeof schema>;
const FIELDS = ["available", "amount", "effectiveFrom"] as const;

const defaults = (cell: PlanLocationPricing): Values => ({
  // A plan nobody has set up yet is switched on by default: people who type a price expect it to go on sale.
  available: cell.available || !cell.current,
  amount: paiseToRupeesInput(cell.current?.amountPaise),
  effectiveFrom: todayIso(),
});

/** Set whether a plan is sold at a location and what it costs, from a chosen date. */
export function PriceModal({
  plan,
  cell,
  onClose,
}: {
  plan: Plan | null;
  cell: PlanLocationPricing | null;
  onClose: () => void;
}) {
  return plan && cell ? <PriceDialog plan={plan} cell={cell} onClose={onClose} /> : null;
}

function PriceDialog({ plan, cell, onClose }: { plan: Plan; cell: PlanLocationPricing; onClose: () => void }) {
  const toast = useToast();
  const save = useSetPlanLocation(plan.id, cell.locationId);
  const history = usePriceHistory(plan.id, cell.locationId, true);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    control,
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: defaults(cell) });

  const available = useWatch({ control, name: "available" });

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    const paise = rupeesToPaise(values.amount);
    if (values.amount !== "" && paise === null) {
      setError("amount", { message: "Enter an amount like 1500 or 1499.50" });
      return;
    }
    if (paise !== null && (paise < 1 || paise > MAX_PAISE)) {
      setError("amount", { message: paise < 1 ? "Price must be more than ₹0" : "Price cannot be more than ₹1,00,000" });
      return;
    }
    if (values.available && paise === null && !cell.current) {
      setError("amount", { message: "Set a price before offering this plan" });
      return;
    }
    const priceChanged = paise !== null && paise !== cell.current?.amountPaise;
    try {
      await save.mutateAsync({
        available: values.available,
        ...(priceChanged ? { amountPaise: paise, effectiveFrom: values.effectiveFrom } : {}),
      });
      toast.success(values.available ? "Pricing saved" : "Pricing saved. It is not on sale here until you switch it on");
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS, { amountPaise: "amount" }));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={`${plan.name} at ${cell.locationName}`}
      description={`${durationLabel(plan.durationMonths)}. Prices include GST.`}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={save.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="price-form" loading={save.isPending}>
            Save
          </Button>
        </>
      }
    >
      <form id="price-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <Controller
          name="available"
          control={control}
          render={({ field }) => (
            <Switch
              checked={field.value}
              onChange={field.onChange}
              label="Offered at this location"
              description="Turn off to stop selling this plan here. Existing members are not affected."
            />
          )}
        />
        <div className="grid gap-5 sm:grid-cols-2">
          <MoneyField label="Price" hint="Whole rupees or paise, GST included" error={errors.amount?.message} {...register("amount")} />
          <TextField
            label="Applies from"
            type="date"
            min={todayIso()}
            hint="Today, or a future date to schedule a change"
            error={errors.effectiveFrom?.message}
            {...register("effectiveFrom")}
          />
        </div>
        {!available && <p className="text-xs text-muted">The price is kept, so you can switch the plan back on later.</p>}

        <div>
          <h3 className="mb-2.5 text-xs font-semibold tracking-wider text-muted uppercase">Price history</h3>
          {history.isPending ? (
            <Skeleton className="h-16" />
          ) : history.data && history.data.length > 0 ? (
            <ul className="divide-y divide-line rounded-xl border border-line text-sm">
              {history.data.map((h) => (
                <li key={`${h.effectiveFrom}-${h.recordedAt}`} className="flex items-center justify-between gap-3 px-3.5 py-2.5">
                  <span className="font-semibold">{formatMoney(h.amountPaise)}</span>
                  <span className="text-muted">from {formatDate(h.effectiveFrom)}</span>
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-sm text-muted">No price has been set yet.</p>
          )}
        </div>
      </form>
    </Modal>
  );
}
