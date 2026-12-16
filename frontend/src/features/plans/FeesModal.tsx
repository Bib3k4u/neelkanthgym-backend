"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button, FormError, Modal, MoneyField, TextField, useToast } from "@/components/ui";
import type { Location, LocationPricing } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { MAX_PAISE, paiseToRupeesInput, rupeesToPaise, todayIso } from "@/lib/format";
import { useSetFees } from "./hooks";

const schema = z.object({ joining: z.string().trim(), dayPass: z.string().trim(), effectiveFrom: z.string() });
type Values = z.infer<typeof schema>;
const FIELDS = ["joining", "dayPass", "effectiveFrom"] as const;

const defaults = (p?: LocationPricing): Values => ({
  joining: paiseToRupeesInput(p?.joiningFeePaise),
  dayPass: paiseToRupeesInput(p?.dayPassFeePaise),
  effectiveFrom: todayIso(),
});

/** The one-off joining fee and the day pass price for a location. */
export function FeesModal({ location, pricing, onClose }: { location: Location | null; pricing?: LocationPricing; onClose: () => void }) {
  return location ? <FeesDialog location={location} pricing={pricing} onClose={onClose} /> : null;
}

function FeesDialog({ location, pricing, onClose }: { location: Location; pricing?: LocationPricing; onClose: () => void }) {
  const toast = useToast();
  const save = useSetFees(location.id);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: defaults(pricing) });

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    const joining = values.joining === "" ? null : rupeesToPaise(values.joining);
    const dayPass = values.dayPass === "" ? null : rupeesToPaise(values.dayPass);
    if (values.joining !== "" && joining === null) {
      setError("joining", { message: "Enter an amount like 500" });
      return;
    }
    if (values.dayPass !== "" && dayPass === null) {
      setError("dayPass", { message: "Enter an amount like 200" });
      return;
    }
    for (const [field, paise] of [["joining", joining], ["dayPass", dayPass]] as const) {
      if (paise !== null && paise > MAX_PAISE) {
        setError(field, { message: "Cannot be more than ₹1,00,000" });
        return;
      }
    }
    try {
      await save.mutateAsync({
        ...(joining !== null ? { joiningFeePaise: joining } : {}),
        ...(dayPass !== null ? { dayPassFeePaise: dayPass } : {}),
        effectiveFrom: values.effectiveFrom,
      });
      toast.success("Fees saved");
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS, { joiningFeePaise: "joining", dayPassFeePaise: "dayPass" }));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={`Fees at ${location.name}`}
      description="One-off charges, GST included. Use 0 for none."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={save.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="fees-form" loading={save.isPending}>
            Save fees
          </Button>
        </>
      }
    >
      <form id="fees-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <div className="grid gap-5 sm:grid-cols-2">
          <MoneyField label="Joining fee" hint="Charged once to a new member" error={errors.joining?.message} {...register("joining")} />
          <MoneyField label="Day pass" hint="Single visit" error={errors.dayPass?.message} {...register("dayPass")} />
        </div>
        <TextField label="Applies from" type="date" min={todayIso()} error={errors.effectiveFrom?.message} {...register("effectiveFrom")} />
      </form>
    </Modal>
  );
}
