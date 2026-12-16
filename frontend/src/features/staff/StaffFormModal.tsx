"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { Controller, useForm } from "react-hook-form";
import { Button, FormError, Modal, PhoneField, Switch, TextField, useToast } from "@/components/ui";
import { applyServerErrors, clean } from "@/lib/forms";
import { useCreateStaff } from "./hooks";
import { LocationPicker } from "./LocationPicker";
import { RolePicker } from "./RolePicker";
import { createStaffSchema, type CreateStaffValues } from "./schemas";

const EMPTY: CreateStaffValues = {
  username: "",
  phone: "",
  email: "",
  fullName: "",
  roles: [],
  locationIds: [],
  loginEnabled: true,
};
const FIELDS = ["username", "phone", "email", "fullName", "roles", "locationIds", "loginEnabled"] as const;

/** The form mounts only while the dialog is open, so every opening starts from a clean slate. */
export function StaffFormModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  return open ? <StaffFormDialog onClose={onClose} /> : null;
}

function StaffFormDialog({ onClose }: { onClose: () => void }) {
  const toast = useToast();
  const create = useCreateStaff();
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<CreateStaffValues>({ resolver: zodResolver(createStaffSchema), defaultValues: EMPTY });

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await create.mutateAsync(clean(values));
      toast.success("Staff member added");
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Add staff member"
      description="They can sign in with Google once login is switched on and their email matches."
      size="lg"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={create.isPending}>
            Cancel
          </Button>
          <Button type="submit" form="staff-form" loading={create.isPending}>
            Add staff
          </Button>
        </>
      }
    >
      <form id="staff-form" onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <div className="grid gap-5 sm:grid-cols-2">
          <TextField label="Username" autoComplete="off" error={errors.username?.message} hint="Optional: made from the name if left empty" {...register("username")} />
          <Controller
            name="phone"
            control={control}
            render={({ field }) => (
              <PhoneField label="Phone" hint="Optional" value={field.value} onChange={field.onChange} onBlur={field.onBlur} error={errors.phone?.message} />
            )}
          />
          <TextField label="Full name" error={errors.fullName?.message} {...register("fullName")} />
          <TextField
            label="Email (Google account)"
            type="email"
            autoComplete="off"
            error={errors.email?.message}
            hint="Optional, but needed to sign in"
            {...register("email")}
          />
        </div>
        <Controller name="roles" control={control} render={({ field }) => <RolePicker value={field.value} onChange={field.onChange} error={errors.roles?.message} />} />
        <Controller
          name="locationIds"
          control={control}
          render={({ field }) => (
            <LocationPicker value={field.value} onChange={field.onChange} error={errors.locationIds?.message} hint="Super admins can work at every location." />
          )}
        />
        <div className="space-y-1.5">
          <Controller
            name="loginEnabled"
            control={control}
            render={({ field }) => (
              <Switch checked={field.value} onChange={field.onChange} label="Allow sign-in" description="Lets this person sign in with their Google account." />
            )}
          />
          {errors.loginEnabled?.message && <p role="alert" className="text-xs font-medium text-danger">{errors.loginEnabled.message}</p>}
        </div>
      </form>
    </Modal>
  );
}
