"use client";

import { CheckRow, Spinner } from "@/components/ui";
import { useLocations } from "@/features/locations/hooks";

/** Multi-select of locations, used on the staff forms. */
export function LocationPicker({
  value,
  onChange,
  error,
  hint,
}: {
  value: string[];
  onChange: (next: string[]) => void;
  error?: string;
  hint?: string;
}) {
  const { data, isPending } = useLocations();
  const locations = (data ?? []).filter((l) => l.active || value.includes(l.id));

  const toggle = (id: string, checked: boolean) =>
    onChange(checked ? [...value, id] : value.filter((v) => v !== id));

  return (
    <fieldset className="space-y-2.5">
      <legend className="mb-1.5 text-sm font-semibold">Locations</legend>
      {isPending ? (
        <Spinner />
      ) : (
        <div className="grid gap-2.5 sm:grid-cols-2">
          {locations.map((l) => (
            <CheckRow
              key={l.id}
              checked={value.includes(l.id)}
              onChange={(c) => toggle(l.id, c)}
              title={l.name}
              description={l.active ? l.code : `${l.code} · inactive`}
            />
          ))}
        </div>
      )}
      {error ? <p role="alert" className="text-xs font-medium text-danger">{error}</p> : hint && <p className="text-xs text-muted">{hint}</p>}
    </fieldset>
  );
}
