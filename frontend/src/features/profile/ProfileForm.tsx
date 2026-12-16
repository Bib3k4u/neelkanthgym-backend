"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button, Card, CardHeader, FormError, TextareaField, TextField, useToast } from "@/components/ui";
import { useAuth, useCurrentUser } from "@/features/auth/AuthProvider";
import { PhotoUploader } from "@/features/media/PhotoUploader";
import { useRemoveStaffPhoto, useSetStaffPhoto, useUpdateMyProfile } from "@/features/staff/hooks";
import type { Staff } from "@/lib/api/types";
import { applyServerErrors, clean } from "@/lib/forms";

const schema = z.object({
  fullName: z.string().trim().max(120),
  bio: z.string().trim().max(1000),
});
type Values = z.infer<typeof schema>;
const FIELDS = ["fullName", "bio"] as const;

const toValues = (s: Staff): Values => ({ fullName: s.fullName ?? "", bio: s.bio ?? "" });

/** What a staff member may change about themselves. Roles and access are not editable here. */
export function ProfileForm() {
  const user = useCurrentUser();
  const { setUser } = useAuth();
  const toast = useToast();
  const update = useUpdateMyProfile();
  const setPhoto = useSetStaffPhoto();
  const removePhoto = useRemoveStaffPhoto();
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isDirty },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: toValues(user) });

  useEffect(() => reset(toValues(user)), [user, reset]);

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      setUser(await update.mutateAsync(clean(values)));
      toast.success("Profile saved");
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  return (
    <Card>
      <CardHeader title="About you" description="Shown to your team. Your username, phone and email are managed by the Super admin." />
      <div className="mb-6">
        <PhotoUploader
          name={user.fullName ?? user.username}
          photoUrl={user.photoUrl}
          onUploaded={async (receipt) => setUser(await setPhoto.mutateAsync(receipt))}
          onRemove={async () => setUser(await removePhoto.mutateAsync())}
          removing={removePhoto.isPending}
        />
      </div>
      <form onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <div className="grid gap-5 sm:grid-cols-2">
          <TextField label="Full name" error={errors.fullName?.message} {...register("fullName")} />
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
