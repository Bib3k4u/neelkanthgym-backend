import { CheckRow } from "@/components/ui";
import type { Role } from "@/lib/api/types";
import { ALL_ROLES, ROLE_HINT, ROLE_LABEL } from "@/lib/permissions";

/** Multi-select of roles. A person can hold several (e.g. Location admin + Trainer). */
export function RolePicker({
  value,
  onChange,
  error,
}: {
  value: Role[];
  onChange: (next: Role[]) => void;
  error?: string;
}) {
  const toggle = (role: Role, checked: boolean) =>
    onChange(checked ? [...value, role] : value.filter((r) => r !== role));

  return (
    <fieldset className="space-y-2.5">
      <legend className="mb-1.5 text-sm font-semibold">Roles</legend>
      <div className="grid gap-2.5 sm:grid-cols-3">
        {ALL_ROLES.map((role) => (
          <CheckRow
            key={role}
            checked={value.includes(role)}
            onChange={(c) => toggle(role, c)}
            title={ROLE_LABEL[role]}
            description={ROLE_HINT[role]}
          />
        ))}
      </div>
      {error && <p role="alert" className="text-xs font-medium text-danger">{error}</p>}
    </fieldset>
  );
}
