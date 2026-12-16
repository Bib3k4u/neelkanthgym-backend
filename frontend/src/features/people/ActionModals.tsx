"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { Button, FormError, Modal, SelectField, TextareaField, TextField, useToast } from "@/components/ui";
import { useLocations } from "@/features/locations/hooks";
import type { FollowUpStatus, PersonDetail, PaymentMode, TrialType } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { todayIso } from "@/lib/format";
import { useRecordTrial, useSetFollowUp, useTransferPerson } from "./hooks";
import { ALL_PAYMENT_MODES, FOLLOW_UP_CHOICES, FOLLOW_UP_LABEL, PAYMENT_MODE_LABEL, TRIAL_TYPE_LABEL } from "./labels";

/* Each dialog mounts its form only while open, so every opening starts from a clean slate. */

// ------------------------------------------------------------------ follow-up

const followUpSchema = z.object({
  status: z.enum(["NEW", "CONTACTED", "WILL_JOIN", "NOT_INTERESTED", "JOINED"]),
  date: z.string().refine((v) => v === "" || v >= todayIso(), "Choose today or a later date"),
});
type FollowUpValues = z.infer<typeof followUpSchema>;

export function FollowUpModal({ open, onClose, person }: { open: boolean; onClose: () => void; person: PersonDetail }) {
  return open ? <FollowUpDialog onClose={onClose} person={person} /> : null;
}

function FollowUpDialog({ onClose, person }: { onClose: () => void; person: PersonDetail }) {
  const toast = useToast();
  const save = useSetFollowUp(person.id);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FollowUpValues>({
    resolver: zodResolver(followUpSchema),
    defaultValues: { status: person.followUpStatus && person.followUpStatus !== "JOINED" ? person.followUpStatus : "CONTACTED", date: person.followUpDate ?? "" },
  });

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    try {
      await save.mutateAsync({ status: v.status as FollowUpStatus, date: v.date === "" ? undefined : v.date });
      toast.success("Follow-up saved");
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ["status", "date"]));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Follow-up"
      description={`Where does ${person.fullName} stand, and when should someone get back to them?`}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={save.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="followup-form" loading={save.isPending}>
            Save
          </Button>
        </>
      }
    >
      <form id="followup-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <SelectField label="Status" error={errors.status?.message} {...register("status")}>
          {FOLLOW_UP_CHOICES.map((s) => (
            <option key={s} value={s}>
              {FOLLOW_UP_LABEL[s]}
            </option>
          ))}
        </SelectField>
        <TextField label="Follow up on" type="date" min={todayIso()} error={errors.date?.message} hint="Leave empty if no reminder is needed" {...register("date")} />
      </form>
    </Modal>
  );
}

// ---------------------------------------------------------------------- trial

const trialSchema = z
  .object({
    visitDate: z.string().min(1, "Choose the visit date"),
    type: z.enum(["FREE", "DAY_PASS"]),
    fee: z.string(),
    paymentMode: z.enum(["", "CASH", "UPI", "CARD", "BANK_TRANSFER", "OTHER"]),
    notes: z.string().trim().max(500),
  })
  .superRefine((v, ctx) => {
    if (v.type === "DAY_PASS" && v.fee.trim() !== "" && !/^\d+$/.test(v.fee.trim())) {
      ctx.addIssue({ code: "custom", path: ["fee"], message: "Enter the amount in whole rupees" });
    }
  });
type TrialValues = z.infer<typeof trialSchema>;

export function TrialModal({
  open,
  onClose,
  person,
  dayPassFeePaise,
}: {
  open: boolean;
  onClose: () => void;
  person: PersonDetail;
  /** The branch's current day pass fee, shown as the default. Unknown (undefined) when the person cannot see pricing. */
  dayPassFeePaise?: number;
}) {
  return open ? <TrialDialog onClose={onClose} person={person} dayPassFeePaise={dayPassFeePaise} /> : null;
}

function TrialDialog({ onClose, person, dayPassFeePaise }: { onClose: () => void; person: PersonDetail; dayPassFeePaise?: number }) {
  const toast = useToast();
  const save = useRecordTrial(person.id);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<TrialValues>({
    resolver: zodResolver(trialSchema),
    defaultValues: { visitDate: todayIso(), type: "FREE", fee: "", paymentMode: "", notes: "" },
  });
  const [type, fee] = useWatch({ control, name: ["type", "fee"] });
  const defaultRupees = dayPassFeePaise === undefined ? undefined : dayPassFeePaise / 100;
  const paying = type === "DAY_PASS" && (fee.trim() === "" ? (defaultRupees ?? 0) > 0 || defaultRupees === undefined : Number(fee) > 0);

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    if (paying && v.paymentMode === "") {
      setError("paymentMode", { type: "validate", message: "Choose how it was paid" });
      return;
    }
    try {
      await save.mutateAsync({
        visitDate: v.visitDate,
        type: v.type as TrialType,
        feePaise: v.type === "DAY_PASS" && v.fee.trim() !== "" ? Number(v.fee) * 100 : undefined,
        paymentMode: paying ? (v.paymentMode as PaymentMode) : undefined,
        notes: v.notes.trim() === "" ? undefined : v.notes.trim(),
      });
      toast.success(v.type === "FREE" ? "Trial recorded" : "Day pass recorded");
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ["visitDate", "type", "paymentMode", "notes"], { feePaise: "fee" }));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Record trial or day pass"
      description={`A visit by ${person.fullName} before they join.`}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={save.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="trial-form" loading={save.isPending}>
            Record visit
          </Button>
        </>
      }
    >
      <form id="trial-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <div className="grid gap-5 sm:grid-cols-2">
          <SelectField label="Type" {...register("type")}>
            {(["FREE", "DAY_PASS"] as const).map((t) => (
              <option key={t} value={t}>
                {TRIAL_TYPE_LABEL[t]}
              </option>
            ))}
          </SelectField>
          <TextField label="Visit date" type="date" required error={errors.visitDate?.message} {...register("visitDate")} />
        </div>
        {type === "DAY_PASS" && (
          <div className="grid gap-5 sm:grid-cols-2">
            <TextField
              label="Fee (₹)"
              inputMode="numeric"
              autoComplete="off"
              prefix="₹"
              placeholder={defaultRupees === undefined ? "Branch day pass fee" : String(defaultRupees)}
              error={errors.fee?.message}
              hint="Leave empty to charge the branch's day pass fee. Enter 0 for a free pass."
              {...register("fee")}
            />
            {paying && (
              <SelectField label="Paid by" required error={errors.paymentMode?.message} {...register("paymentMode")}>
                <option value="">Choose</option>
                {ALL_PAYMENT_MODES.map((m) => (
                  <option key={m} value={m}>
                    {PAYMENT_MODE_LABEL[m]}
                  </option>
                ))}
              </SelectField>
            )}
          </div>
        )}
        <TextareaField label="Notes" rows={2} error={errors.notes?.message} {...register("notes")} />
      </form>
    </Modal>
  );
}

// ------------------------------------------------------------------- transfer

const transferSchema = z.object({
  toLocationId: z.string().min(1, "Choose the new location"),
  reason: z.string().trim().max(300),
});
type TransferValues = z.infer<typeof transferSchema>;

export function TransferModal({ open, onClose, person }: { open: boolean; onClose: () => void; person: PersonDetail }) {
  return open ? <TransferDialog onClose={onClose} person={person} /> : null;
}

function TransferDialog({ onClose, person }: { onClose: () => void; person: PersonDetail }) {
  const toast = useToast();
  const save = useTransferPerson(person.id);
  const { data: locations = [] } = useLocations();
  const targets = locations.filter((l) => l.active && l.id !== person.locationId);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<TransferValues>({ resolver: zodResolver(transferSchema), defaultValues: { toLocationId: "", reason: "" } });

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    try {
      await save.mutateAsync({ toLocationId: v.toLocationId, reason: v.reason.trim() === "" ? undefined : v.reason.trim() });
      toast.success(`${person.fullName} was transferred`);
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ["toLocationId", "reason"]));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Transfer to another location"
      description="Their history stays with them. If you are not allowed to see the other location, they will disappear from your list. An assigned trainer is cleared unless they also work at the new location."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={save.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="transfer-form" loading={save.isPending}>
            Transfer
          </Button>
        </>
      }
    >
      <form id="transfer-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <SelectField label="New location" required error={errors.toLocationId?.message} {...register("toLocationId")}>
          <option value="">Choose a location</option>
          {targets.map((l) => (
            <option key={l.id} value={l.id}>
              {l.name}
            </option>
          ))}
        </SelectField>
        <TextareaField label="Reason" rows={2} hint="Optional" error={errors.reason?.message} {...register("reason")} />
      </form>
    </Modal>
  );
}
