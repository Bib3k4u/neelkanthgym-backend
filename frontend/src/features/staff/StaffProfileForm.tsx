"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect, useState } from "react";
import { Controller, useForm } from "react-hook-form";
import { Button, Card, CardHeader, FormError, PhoneField, TextareaField, TextField, useToast } from "@/components/ui";
import type { Staff } from "@/lib/api/types";
import { applyServerErrors, clean } from "@/lib/forms";
import { PhotoUploader } from "@/features/media/PhotoUploader";
import { useRemoveStaffPhoto, useSetStaffPhoto, useUpdateStaffProfile } from "./hooks";
import { staffProfileSchema, type StaffProfileValues } from "./schemas";

const FIELDS = ["username", "phone", "email", "fullName", "bio"] as const;

function toValues(s: Staff): StaffProfileValues {
  return {
    username: s.username,
    phone: s.phone ?? "",
    email: s.email ?? "",
    fullName: s.fullName ?? "",
    bio: s.bio ?? "",
  };
}

/** SuperAdmin edits a person's profile details. */
export function StaffProfileForm({ staff }: { staff: Staff }) {
  const toast = useToast();
  const update = useUpdateStaffProfile(staff.id);
  const setPhoto = useSetStaffPhoto(staff.id);
  const removePhoto = useRemoveStaffPhoto(staff.id);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    control,
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isDirty },
  } = useForm<StaffProfileValues>({ resolver: zodResolver(staffProfileSchema), defaultValues: toValues(staff) });

  useEffect(() => reset(toValues(staff)), [staff, reset]);

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await update.mutateAsync(clean(values));
      toast.success("Profile saved");
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  return (
    <Card>
      <CardHeader title="Profile" description="Contact details and how this person appears to the team." />
      <div className="mb-6">
        <PhotoUploader
          name={staff.fullName ?? staff.username}
          photoUrl={staff.photoUrl}
          onUploaded={(receipt) => setPhoto.mutateAsync(receipt)}
          onRemove={() => removePhoto.mutateAsync()}
          removing={removePhoto.isPending}
        />
      </div>
      <form onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <div className="grid gap-5 sm:grid-cols-2">
          <TextField label="Username" required error={errors.username?.message} {...register("username")} />
          <TextField label="Full name" error={errors.fullName?.message} {...register("fullName")} />
          <Controller
            name="phone"
            control={control}
            render={({ field }) => (
              <PhoneField label="Phone" hint="Optional" value={field.value} onChange={field.onChange} onBlur={field.onBlur} error={errors.phone?.message} />
            )}
          />
          <TextField
            label="Email (Google account)"
            type="email"
            error={errors.email?.message}
            hint="Must match the Google account they sign in with"
            {...register("email")}
          />
          <TextareaField label="Bio" className="sm:col-span-2" error={errors.bio?.message} {...register("bio")} />
        </div>
        <div className="flex justify-end">
          <Button type="submit" loading={update.isPending} disabled={!isDirty}>
            Save profile
          </Button>
        </div>
      </form>
    </Card>
  );
}
