"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button, FormError, Modal, TextareaField, TextField, useToast } from "@/components/ui";
import type { Plan } from "@/lib/api/types";
import { applyServerErrors, clean } from "@/lib/forms";
import { withDigits } from "@/lib/inputs";
import { useCreatePlan, useUpdatePlan } from "./hooks";

const schema = z.object({
  name: z.string().trim().min(1, "Enter a name").max(80),
  durationMonths: z.string().trim().regex(/^\d+$/, "Whole months").refine((v) => Number(v) >= 1 && Number(v) <= 60, "1 to 60 months"),
  description: z.string().trim().max(500),
});
type Values = z.infer<typeof schema>;
const FIELDS = ["name", "durationMonths", "description"] as const;

const defaults = (plan?: Plan): Values => ({
  name: plan?.name ?? "",
  durationMonths: plan ? String(plan.durationMonths) : "",
  description: plan?.description ?? "",
});

/** Create a plan, or rename/describe one. The duration is fixed once created because it prices memberships. */
export function PlanFormModal(props: {
  open: boolean;
  onClose: () => void;
  plan?: Plan;
  /** Offered when editing: archive or restore the plan. */
  onToggleArchive?: (plan: Plan) => void;
}) {
  const { open, ...rest } = props;
  return open ? <PlanFormDialog {...rest} /> : null;
}

function PlanFormDialog({
  onClose,
  plan,
  onToggleArchive,
}: {
  onClose: () => void;
  plan?: Plan;
  onToggleArchive?: (plan: Plan) => void;
}) {
  const toast = useToast();
  const create = useCreatePlan();
  const update = useUpdatePlan(plan?.id ?? "");
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: defaults(plan) });

  const pending = create.isPending || update.isPending;

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    const input = clean(values);
    try {
      if (plan) {
        await update.mutateAsync({ name: values.name, description: input.description });
        toast.success("Plan updated");
      } else {
        await create.mutateAsync({ name: values.name, durationMonths: Number(values.durationMonths), description: input.description });
        toast.success("Plan added. Now set its price for each location");
      }
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={plan ? "Edit plan" : "Add plan"}
      description={plan ? undefined : "A membership length. Prices are set per location afterwards."}
      footer={
        <>
          {plan && onToggleArchive && (
            <Button variant="ghost" className="mr-auto" onClick={() => onToggleArchive(plan)} disabled={pending}>
              {plan.active ? "Archive plan" : "Restore plan"}
            </Button>
          )}
          <Button variant="ghost" onClick={onClose} disabled={pending}>
            Cancel
          </Button>
          <Button type="submit" form="plan-form" loading={pending}>
            {plan ? "Save changes" : "Add plan"}
          </Button>
        </>
      }
    >
      <form id="plan-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <TextField label="Name" required error={errors.name?.message} {...register("name")} />
        <TextField
          label="Duration (months)"
          required
          inputMode="numeric"
          disabled={!!plan}
          hint={plan ? "Duration cannot change after the plan is created." : "For example 1, 3, 6 or 12"}
          error={errors.durationMonths?.message}
          {...withDigits(register("durationMonths"), 2)}
        />
        <TextareaField label="Description" error={errors.description?.message} {...register("description")} />
      </form>
    </Modal>
  );
}
