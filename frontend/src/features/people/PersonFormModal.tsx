"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { Button, FormError, Modal, PhoneField, SelectField, Switch, TextareaField, TextField, useToast } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import type { CreatePersonInput, PersonFields } from "@/lib/api/people";
import type { Gender, LeadSource, PersonDetail } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { formatPhone, todayIso } from "@/lib/format";
import { phoneError } from "@/lib/phone";
import { useCreatePerson, usePhoneLookup, useTrainerOptions, useUpdatePerson } from "./hooks";
import { ALL_GENDERS, ALL_SOURCES, GENDER_LABEL, SOURCE_LABEL, STAGE_LABEL } from "./labels";
import { personSchema, type PersonFormValues } from "./schemas";

const FIELDS = [
  "fullName",
  "phone",
  "email",
  "gender",
  "dateOfBirth",
  "address",
  "emergencyContactName",
  "emergencyContactPhone",
  "photoUrl",
  "locationId",
  "stage",
  "source",
  "partnerName",
  "assignedTrainerId",
  "whatsappConsent",
  "notes",
  "followUpDate",
] as const;

/** Adds a person, or edits one when `person` is given. Mounts its form only while open so each opening starts clean. */
export function PersonFormModal({
  open,
  onClose,
  person,
  onSaved,
}: {
  open: boolean;
  onClose: () => void;
  person?: PersonDetail;
  onSaved?: (saved: PersonDetail) => void;
}) {
  const { data: locations } = useLocations();
  return open && locations ? <PersonFormDialog onClose={onClose} person={person} onSaved={onSaved} /> : null;
}

function PersonFormDialog({ onClose, person, onSaved }: { onClose: () => void; person?: PersonDetail; onSaved?: (saved: PersonDetail) => void }) {
  const editing = person !== undefined;
  const toast = useToast();
  const { can } = useAuth();
  const { data: locations = [] } = useLocations();
  const create = useCreatePerson();
  const update = useUpdatePerson(person?.id ?? "");
  const [formError, setFormError] = useState<string | null>(null);

  const openLocations = locations.filter((l) => l.active);
  const canAddMember = can("MEMBER_CREATE");
  const canAddLead = can("LEAD_MANAGE") || canAddMember;

  const {
    register,
    control,
    handleSubmit,
    setError,
    setValue,
    formState: { errors },
  } = useForm<PersonFormValues>({
    resolver: zodResolver(personSchema),
    defaultValues: {
      fullName: person?.fullName ?? "",
      phone: person?.phone ?? "",
      email: person?.email ?? "",
      gender: person?.gender ?? "",
      dateOfBirth: person?.dateOfBirth ?? "",
      address: person?.address ?? "",
      emergencyContactName: person?.emergencyContactName ?? "",
      emergencyContactPhone: person?.emergencyContactPhone ?? "",
      photoUrl: person?.photoUrl ?? "",
      locationId: person?.locationId ?? (openLocations.length === 1 ? (openLocations[0]?.id ?? "") : ""),
      stage: canAddLead ? "LEAD" : "MEMBER",
      source: person?.source ?? "",
      partnerName: person?.partnerName ?? "",
      assignedTrainerId: person?.assignedTrainerId ?? "",
      whatsappConsent: person?.whatsappConsent ?? false,
      notes: person?.notes ?? "",
      followUpDate: "",
    },
  });

  const [phone, locationId, source, stage] = useWatch({ control, name: ["phone", "locationId", "source", "stage"] });
  const trainers = useTrainerOptions(locationId);

  // Ask the server whether this number is taken, once it is a complete, valid number.
  const settledPhone = useDebouncedValue(phone, 350);
  const phoneOk = settledPhone !== "" && phoneError(settledPhone) === null && settledPhone === phone;
  const lookup = usePhoneLookup(settledPhone, phoneOk);
  const taken = phoneOk && lookup.data?.exists === true && lookup.data.person?.id !== person?.id;
  const takenBy = lookup.data?.person;

  const saving = create.isPending || update.isPending;

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    if (taken) {
      return;
    }
    const opt = (s: string) => (s.trim() === "" ? undefined : s.trim());
    const fields: PersonFields = {
      fullName: v.fullName.trim(),
      phone: v.phone,
      email: opt(v.email),
      gender: v.gender === "" ? undefined : (v.gender as Gender),
      dateOfBirth: opt(v.dateOfBirth),
      address: opt(v.address),
      emergencyContactName: opt(v.emergencyContactName),
      emergencyContactPhone: opt(v.emergencyContactPhone),
      photoUrl: opt(v.photoUrl),
      source: v.source === "" ? undefined : (v.source as LeadSource),
      partnerName: v.source === "PARTNER" ? opt(v.partnerName) : undefined,
      assignedTrainerId: opt(v.assignedTrainerId),
      whatsappConsent: v.whatsappConsent,
      notes: opt(v.notes),
    };
    try {
      let saved: PersonDetail;
      if (editing) {
        saved = await update.mutateAsync(fields);
      } else {
        const input: CreatePersonInput = {
          ...fields,
          locationId: v.locationId,
          stage: v.stage,
          followUpDate: v.stage === "LEAD" ? opt(v.followUpDate) : undefined,
        };
        saved = await create.mutateAsync(input);
      }
      toast.success(editing ? "Details saved" : `${saved.fullName} was added`);
      onSaved?.(saved);
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  const stageChoices = [...(canAddLead ? (["LEAD"] as const) : []), ...(canAddMember ? (["MEMBER"] as const) : [])];

  return (
    <Modal
      open
      onClose={onClose}
      title={editing ? "Edit details" : "Add person"}
      description={editing ? undefined : "Only name and phone are needed. Everything else can be added later."}
      size="lg"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancel
          </Button>
          <Button type="submit" form="person-form" loading={saving} disabled={taken}>
            {editing ? "Save changes" : "Add person"}
          </Button>
        </>
      }
    >
      <form id="person-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />

        <div className="grid gap-5 sm:grid-cols-2">
          <TextField label="Full name" required autoComplete="off" maxLength={50} error={errors.fullName?.message} {...register("fullName")} />
          <div className="space-y-2">
            <Controller
              name="phone"
              control={control}
              render={({ field }) => (
                <PhoneField label="Phone" required value={field.value} onChange={field.onChange} onBlur={field.onBlur} error={errors.phone?.message} />
              )}
            />
            {taken && (
              <p role="alert" className="rounded-xl border border-warning/40 bg-warning/10 px-3.5 py-2.5 text-xs font-medium text-warning">
                {takenBy ? (
                  <>
                    This number already belongs to{" "}
                    <Link href={`/members/${takenBy.id}`} className="underline" onClick={onClose}>
                      {takenBy.fullName}
                    </Link>{" "}
                    ({STAGE_LABEL[takenBy.stage]}, {formatPhone(takenBy.phone)}).
                  </>
                ) : (
                  "This number already belongs to someone at another location."
                )}
              </p>
            )}
          </div>

          {!editing && (
            <>
              <SelectField
                label="Location"
                required
                error={errors.locationId?.message}
                {...register("locationId", { onChange: () => setValue("assignedTrainerId", "") })}
              >
                <option value="">Choose a location</option>
                {openLocations.map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.name}
                  </option>
                ))}
              </SelectField>
              {stageChoices.length > 1 ? (
                <SelectField label="Add as" hint={stage === "MEMBER" ? "Memberships are sold in the next step of the CRM." : "Record a trial visit later to move them to Trial."} {...register("stage")}>
                  {stageChoices.map((s) => (
                    <option key={s} value={s}>
                      {STAGE_LABEL[s]}
                    </option>
                  ))}
                </SelectField>
              ) : null}
            </>
          )}

          <TextField label="Email" type="email" autoComplete="off" error={errors.email?.message} {...register("email")} />
          <SelectField label="Gender" error={errors.gender?.message} {...register("gender")}>
            <option value="">Not specified</option>
            {ALL_GENDERS.map((g) => (
              <option key={g} value={g}>
                {GENDER_LABEL[g]}
              </option>
            ))}
          </SelectField>
          <TextField label="Date of birth" type="date" max={todayIso()} error={errors.dateOfBirth?.message} {...register("dateOfBirth")} />
          <TextField label="Photo link" placeholder="https://" autoComplete="off" error={errors.photoUrl?.message} hint="Optional. Photo upload comes later." {...register("photoUrl")} />
        </div>

        <div className="grid gap-5 sm:grid-cols-2">
          <SelectField label="How did they find us?" error={errors.source?.message} {...register("source")}>
            <option value="">Not specified</option>
            {ALL_SOURCES.map((s) => (
              <option key={s} value={s}>
                {SOURCE_LABEL[s]}
              </option>
            ))}
          </SelectField>
          {source === "PARTNER" && (
            <TextField label="Partner name" autoComplete="off" error={errors.partnerName?.message} {...register("partnerName")} />
          )}
          <Controller
            name="assignedTrainerId"
            control={control}
            render={({ field }) => (
              <TrainerSelect value={field.value} onChange={field.onChange} loading={trainers.isPending && locationId !== ""} disabled={locationId === ""} options={trainers.data ?? []} />
            )}
          />
          {!editing && stage === "LEAD" && (
            <TextField label="Follow up on" type="date" min={todayIso()} error={errors.followUpDate?.message} hint="Optional reminder date" {...register("followUpDate")} />
          )}
        </div>

        <div className="grid gap-5 sm:grid-cols-2">
          <TextField label="Emergency contact name" autoComplete="off" error={errors.emergencyContactName?.message} {...register("emergencyContactName")} />
          <Controller
            name="emergencyContactPhone"
            control={control}
            render={({ field }) => (
              <PhoneField label="Emergency contact phone" value={field.value} onChange={field.onChange} onBlur={field.onBlur} error={errors.emergencyContactPhone?.message} />
            )}
          />
        </div>

        <TextareaField label="Address" rows={2} error={errors.address?.message} {...register("address")} />
        <TextareaField label="Notes" rows={2} error={errors.notes?.message} {...register("notes")} />

        <Controller
          name="whatsappConsent"
          control={control}
          render={({ field }) => (
            <Switch checked={field.value} onChange={field.onChange} label="OK to message on WhatsApp" description="They agreed to receive gym updates and reminders." />
          )}
        />
      </form>
    </Modal>
  );
}

function TrainerSelect({
  value,
  onChange,
  options,
  loading,
  disabled,
}: {
  value: string;
  onChange: (value: string) => void;
  options: { id: string; name: string }[];
  loading: boolean;
  disabled: boolean;
}) {
  return (
    <SelectField
      label="Assigned trainer"
      value={value}
      disabled={disabled}
      hint={disabled ? "Choose a location first" : undefined}
      onChange={(e) => onChange(e.target.value)}
    >
      <option value="">{loading ? "Loading…" : "No trainer yet"}</option>
      {options.map((t) => (
        <option key={t.id} value={t.id}>
          {t.name}
        </option>
      ))}
    </SelectField>
  );
}
