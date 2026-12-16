"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button, FormError, Modal, TextField, useToast } from "@/components/ui";
import { digitsOnly } from "@/lib/inputs";
import type { MembershipView } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { formatDate } from "@/lib/format";
import { useExtend } from "./hooks";

const schema = z.object({
  days: z.string().regex(/^\d+$/, "Enter the number of days").refine((v) => Number(v) >= 1 && Number(v) <= 365, "Between 1 and 365 days"),
  reason: z.string().trim().min(3, "Give a reason").max(300),
});
type Values = z.infer<typeof schema>;

/** Adds days to a membership (closure days, compensation). Plans queued after it move along. */
export function ExtendModal({ membership, onClose }: { membership: MembershipView | null; onClose: () => void }) {
  return membership ? <ExtendDialog membership={membership} onClose={onClose} /> : null;
}

function ExtendDialog({ membership, onClose }: { membership: MembershipView; onClose: () => void }) {
  const toast = useToast();
  const extend = useExtend();
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: { days: "", reason: "" } });

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    try {
      await extend.mutateAsync({ id: membership.id, days: Number(v.days), reason: v.reason.trim() });
      toast.success("Membership extended");
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ["days", "reason"]));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Extend membership"
      description={`${membership.planName} now ends on ${formatDate(membership.endDate)}.`}
      size="sm"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={extend.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="extend-form" loading={extend.isPending}>
            Extend
          </Button>
        </>
      }
    >
      <form id="extend-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <TextField
          label="Days to add"
          inputMode="numeric"
          autoComplete="off"
          required
          error={errors.days?.message}
          {...register("days", { onChange: (e) => (e.target.value = digitsOnly(e.target.value)) })}
        />
        <TextField label="Reason" required autoComplete="off" error={errors.reason?.message} {...register("reason")} />
      </form>
    </Modal>
  );
}
