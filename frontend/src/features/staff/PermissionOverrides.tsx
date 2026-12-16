"use client";

import { Badge } from "@/components/ui";
import { cn } from "@/lib/cn";
import type { Permission, Role } from "@/lib/api/types";
import { defaultPermissions, PERMISSION_GROUPS } from "@/lib/permissions";

type Overrides = Partial<Record<Permission, boolean>>;
type Choice = "default" | "allow" | "deny";

const CHOICES: { value: Choice; label: string }[] = [
  { value: "default", label: "Role default" },
  { value: "allow", label: "Allow" },
  { value: "deny", label: "Deny" },
];

function choiceOf(overrides: Overrides, key: Permission): Choice {
  const v = overrides[key];
  return v === undefined ? "default" : v ? "allow" : "deny";
}

/**
 * Per-person exceptions on top of the roles. "Role default" follows the role; "Allow" and "Deny"
 * override it for this person only.
 */
export function PermissionOverrides({
  roles,
  value,
  onChange,
  disabled,
}: {
  roles: Role[];
  value: Overrides;
  onChange: (next: Overrides) => void;
  disabled?: boolean;
}) {
  const defaults = defaultPermissions(roles);

  const set = (key: Permission, choice: Choice) => {
    const next = { ...value };
    if (choice === "default") {
      delete next[key];
    } else {
      next[key] = choice === "allow";
    }
    onChange(next);
  };

  return (
    <div className="space-y-6">
      {PERMISSION_GROUPS.map((group) => (
        <div key={group.label}>
          <h3 className="mb-2 text-xs font-semibold tracking-wider text-muted uppercase">{group.label}</h3>
          <ul className="divide-y divide-line rounded-xl border border-line">
            {group.items.map(({ key, label }) => {
              const choice = choiceOf(value, key);
              const allowedByRole = defaults.has(key);
              const effective = choice === "default" ? allowedByRole : choice === "allow";
              return (
                <li key={key} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                  <div className="min-w-0">
                    <p className="text-sm font-semibold">{label}</p>
                    <p className="mt-0.5 flex items-center gap-2 text-xs text-muted">
                      Role {allowedByRole ? "allows" : "does not allow"} this
                      <Badge tone={effective ? "success" : "neutral"}>{effective ? "Allowed" : "Not allowed"}</Badge>
                    </p>
                  </div>
                  <div role="group" aria-label={`${label} override`} className="inline-flex rounded-full border border-line p-0.5">
                    {CHOICES.map((c) => (
                      <button
                        key={c.value}
                        type="button"
                        disabled={disabled}
                        aria-pressed={choice === c.value}
                        onClick={() => set(key, c.value)}
                        className={cn(
                          "h-8 rounded-full px-3 text-xs font-semibold transition disabled:opacity-60",
                          choice === c.value
                            ? c.value === "deny"
                              ? "bg-danger text-on-danger"
                              : c.value === "allow"
                                ? "bg-accent text-ink"
                                : "bg-foreground/12 text-foreground"
                            : "text-muted hover:text-foreground",
                        )}
                      >
                        {c.label}
                      </button>
                    ))}
                  </div>
                </li>
              );
            })}
          </ul>
        </div>
      ))}
    </div>
  );
}
