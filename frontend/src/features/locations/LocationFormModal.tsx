"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { Button, FormError, Modal, PhoneField, TextField, useToast } from "@/components/ui";
import { applyServerErrors, clean } from "@/lib/forms";
import { withDigits } from "@/lib/inputs";
import type { Location } from "@/lib/api/types";
import { AddressFields } from "./AddressFields";
import { useCreateLocation, useUpdateLocation } from "./hooks";
import { LOCATION_FIELDS, locationDefaults, locationSchema, type LocationValues } from "./locationSchema";

const withoutCode = ({ code, ...rest }: LocationValues) => (void code, rest);

/** Create a location, or edit one when {@code location} is given. The code is fixed after creation. */
export function LocationFormModal({ open, onClose, location }: { open: boolean; onClose: () => void; location?: Location }) {
  return open ? <LocationFormDialog onClose={onClose} location={location} /> : null;
}

function LocationFormDialog({ onClose, location }: { onClose: () => void; location?: Location }) {
  const toast = useToast();
  const create = useCreateLocation();
  const update = useUpdateLocation(location?.id ?? "");
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    control,
    setValue,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<LocationValues>({ resolver: zodResolver(locationSchema), defaultValues: locationDefaults(location) });

  const country = useWatch({ control, name: "country" });
  const state = useWatch({ control, name: "state" });
  const pending = create.isPending || update.isPending;

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    const input = clean(values);
    try {
      if (location) {
        await update.mutateAsync(withoutCode(input));
        toast.success("Location updated");
      } else {
        await create.mutateAsync(input as LocationValues);
        toast.success("Location added");
      }
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, LOCATION_FIELDS));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={location ? "Edit location" : "Add location"}
      description={location ? undefined : "A branch of the gym. Staff, members and prices are tied to a location."}
      size="lg"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={pending}>
            Cancel
          </Button>
          <Button type="submit" form="location-form" loading={pending}>
            {location ? "Save changes" : "Add location"}
          </Button>
        </>
      }
    >
      <form id="location-form" onSubmit={onSubmit} noValidate className="grid gap-5 sm:grid-cols-2">
        <FormError message={formError} className="sm:col-span-2" />
        <TextField label="Name" required error={errors.name?.message} {...register("name")} className="sm:col-span-1" />
        <TextField
          label="Code"
          required
          disabled={!!location}
          hint={location ? "The code cannot change; it appears on receipts." : "Short, e.g. LNX. Used on receipts."}
          error={errors.code?.message}
          {...register("code")}
        />
        <TextField label="Address" required error={errors.addressLine?.message} {...register("addressLine")} className="sm:col-span-2" />
        <AddressFields control={control} errors={errors} country={country} state={state} setValue={setValue} />
        <TextField
          label={country === "India" ? "Pincode" : "Postal code"}
          inputMode={country === "India" ? "numeric" : "text"}
          error={errors.pincode?.message}
          {...(country === "India" ? withDigits(register("pincode"), 6) : register("pincode"))}
        />
        <Controller
          name="phone"
          control={control}
          render={({ field }) => <PhoneField label="Phone" value={field.value} onChange={field.onChange} onBlur={field.onBlur} error={errors.phone?.message} />}
        />
        <Controller
          name="whatsappNumber"
          control={control}
          render={({ field }) => (
            <PhoneField label="WhatsApp number" value={field.value} onChange={field.onChange} onBlur={field.onBlur} error={errors.whatsappNumber?.message} />
          )}
        />
        <TextField label="Email" type="email" error={errors.email?.message} {...register("email")} />
        <TextField label="Google Maps link" hint="Optional, https only" error={errors.mapLink?.message} {...register("mapLink")} className="sm:col-span-2" />
      </form>
    </Modal>
  );
}
