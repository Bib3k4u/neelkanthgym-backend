"use client";

import { useMemo } from "react";
import { type Control, Controller, type FieldErrors, type UseFormSetValue } from "react-hook-form";
import { SelectField, TextField } from "@/components/ui";
import { useGeoData, withCurrent } from "@/lib/geo";
import type { LocationValues } from "./locationSchema";

/**
 * Country, state and city as linked dropdowns. Picking a country narrows the states, picking a state
 * narrows the cities. Where the data has no list (some countries have no states), it falls back to typing.
 */
export function AddressFields({
  control,
  errors,
  country,
  state,
  setValue,
}: {
  control: Control<LocationValues>;
  errors: FieldErrors<LocationValues>;
  country: string;
  state: string;
  setValue: UseFormSetValue<LocationValues>;
}) {
  const geo = useGeoData();

  const countries = useMemo(() => (geo ? geo.Country.getAllCountries().map((c) => ({ value: c.name, label: c.name, iso: c.isoCode })) : []), [geo]);
  const countryIso = countries.find((c) => c.value === country)?.iso;

  const states = useMemo(
    () => (geo && countryIso ? geo.State.getStatesOfCountry(countryIso).map((s) => ({ value: s.name, label: s.name, iso: s.isoCode })) : []),
    [geo, countryIso],
  );
  const stateIso = states.find((s) => s.value === state)?.iso;

  const cities = useMemo(
    () =>
      geo && countryIso && stateIso
        ? [...new Set(geo.City.getCitiesOfState(countryIso, stateIso).map((c) => c.name))].map((name) => ({ value: name, label: name }))
        : [],
    [geo, countryIso, stateIso],
  );

  return (
    <>
      <Controller
        name="country"
        control={control}
        render={({ field }) => (
          <SelectField
            label="Country"
            required
            disabled={!geo}
            value={field.value}
            onChange={(e) => {
              field.onChange(e.target.value);
              setValue("state", "", { shouldDirty: true });
              setValue("city", "", { shouldDirty: true });
            }}
            error={errors.country?.message}
          >
            {withCurrent(countries, field.value).map((o) => (
              <option key={o.value} value={o.value}>
                {o.label}
              </option>
            ))}
          </SelectField>
        )}
      />
      <Controller
        name="state"
        control={control}
        render={({ field }) =>
          states.length > 0 || !geo ? (
            <SelectField
              label="State"
              disabled={!geo}
              value={field.value}
              onChange={(e) => {
                field.onChange(e.target.value);
                setValue("city", "", { shouldDirty: true });
              }}
              error={errors.state?.message}
            >
              <option value="">Select state</option>
              {withCurrent(states, field.value).map((o) => (
                <option key={o.value} value={o.value}>
                  {o.label}
                </option>
              ))}
            </SelectField>
          ) : (
            <TextField label="State / region" value={field.value} onChange={field.onChange} error={errors.state?.message} />
          )
        }
      />
      <Controller
        name="city"
        control={control}
        render={({ field }) =>
          cities.length > 0 ? (
            <SelectField label="City" value={field.value} onChange={(e) => field.onChange(e.target.value)} error={errors.city?.message}>
              <option value="">Select city</option>
              {withCurrent(cities, field.value).map((o) => (
                <option key={o.value} value={o.value}>
                  {o.label}
                </option>
              ))}
            </SelectField>
          ) : (
            <TextField label="City" value={field.value} onChange={field.onChange} error={errors.city?.message} />
          )
        }
      />
    </>
  );
}
