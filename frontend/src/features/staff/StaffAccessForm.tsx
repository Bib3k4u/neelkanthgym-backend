"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect, useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { Button, Card, CardHeader, FormError, Switch, useToast } from "@/components/ui";
import type { Permission, Staff } from "@/lib/api/types";
import { applyServerErrors } from "@/lib/forms";
import { useUpdateStaffAccess } from "./hooks";
import { LocationPicker } from "./LocationPicker";
import { PermissionOverrides } from "./PermissionOverrides";
import { RolePicker } from "./RolePicker";
import { accessRules, ROLE_VALUES } from "./schemas";

type Overrides = Partial<Record<Permission, boolean>>;

const schema = z.object({
  roles: z.array(z.enum(ROLE_VALUES)).min(1, "Choose at least one role"),
  locationIds: z.array(z.string()),
  loginEnabled: z.boolean(),
  active: z.boolean(),
  permissionOverrides: z.record(z.string(), z.boolean()),
});
type Values = z.infer<typeof schema>;
const FIELDS = ["roles", "locationIds", "loginEnabled", "active", "permissionOverrides"] as const;

const toValues = (s: Staff): Values => ({
  roles: s.roles,
  locationIds: s.locationIds,
  loginEnabled: s.loginEnabled,
  active: s.active,
  permissionOverrides: s.permissionOverrides as Record<string, boolean>,
});

/** SuperAdmin controls roles, locations, sign-in and per-person permission exceptions. */
export function StaffAccessForm({ staff, isSelf }: { staff: Staff; isSelf: boolean }) {
  const toast = useToast();
  const update = useUpdateStaffAccess(staff.id);
  const [formError, setFormError] = useState<string | null>(null);
  const hasEmail = Boolean(staff.email);

  const {
    control,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isDirty },
  } = useForm<Values>({
    resolver: zodResolver(schema.superRefine((v, ctx) => accessRules(v, ctx, hasEmail))),
    defaultValues: toValues(staff),
  });

  useEffect(() => reset(toValues(staff)), [staff, reset]);
  const roles = useWatch({ control, name: "roles" });
  const overrides = useWatch({ control, name: "permissionOverrides" });
  const overrideCount = Object.keys(overrides ?? {}).length;
  const [showExceptions, setShowExceptions] = useState(false);

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await update.mutateAsync({ ...values, permissionOverrides: values.permissionOverrides as Overrides });
      toast.success("Access updated. It takes effect immediately");
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  return (
    <Card>
      <CardHeader title="Access" description="What this person can do, and where. Changes apply on their next click." />
      <form onSubmit={onSubmit} noValidate className="space-y-6">
        <FormError message={formError} />
        {isSelf && (
          <p className="rounded-xl border border-line bg-glass px-3.5 py-2.5 text-sm text-muted">
            This is your own account. You cannot remove your own Super admin access or deactivate yourself.
          </p>
        )}
        <Controller name="roles" control={control} render={({ field }) => <RolePicker value={field.value} onChange={field.onChange} error={errors.roles?.message} />} />
        <Controller
          name="locationIds"
          control={control}
          render={({ field }) => (
            <LocationPicker value={field.value} onChange={field.onChange} error={errors.locationIds?.message} hint="Super admins can work at every location." />
          )}
        />

        <div className="space-y-5 rounded-xl border border-line p-4">
          <Controller
            name="active"
            control={control}
            render={({ field }) => (
              <Switch checked={field.value} onChange={field.onChange} label="Active" description="Inactive staff cannot sign in or be assigned new work." />
            )}
          />
          <div className="space-y-1.5">
            <Controller
              name="loginEnabled"
              control={control}
              render={({ field }) => (
                <Switch
                  checked={field.value}
                  onChange={field.onChange}
                  label="Allow sign-in"
                  description={hasEmail ? `Signs in with ${staff.email}` : "Add an email on the Profile card first."}
                />
              )}
            />
            {errors.loginEnabled?.message && <p role="alert" className="text-xs font-medium text-danger">{errors.loginEnabled.message}</p>}
          </div>
        </div>

        <div>
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h3 className="mb-1 text-sm font-bold">Permission exceptions</h3>
              <p className="text-sm text-muted">Start from the roles above, then allow or deny individual actions for this person only.</p>
            </div>
            <Button variant="secondary" size="sm" aria-expanded={showExceptions} onClick={() => setShowExceptions((v) => !v)}>
              {showExceptions ? "Hide" : overrideCount > 0 ? `Review ${overrideCount} set` : "Customise"}
            </Button>
          </div>
          <div className={showExceptions ? "mt-4" : "hidden"}>
            <Controller
              name="permissionOverrides"
              control={control}
              render={({ field }) => <PermissionOverrides roles={roles} value={field.value as Overrides} onChange={field.onChange} />}
            />
          </div>
        </div>

        <div className="flex justify-end">
          <Button type="submit" loading={update.isPending} disabled={!isDirty}>
            Save access
          </Button>
        </div>
      </form>
    </Card>
  );
}
