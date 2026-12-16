import { Badge } from "@/components/ui";
import type { Role, Staff } from "@/lib/api/types";
import { ROLE_LABEL } from "@/lib/permissions";

export function RoleBadges({ roles }: { roles: Role[] }) {
  return (
    <div className="flex flex-wrap gap-1.5">
      {roles.map((r) => (
        <Badge key={r} tone={r === "SUPER_ADMIN" ? "accent" : "neutral"}>
          {ROLE_LABEL[r]}
        </Badge>
      ))}
    </div>
  );
}

export function StaffStatusBadges({ staff }: { staff: Pick<Staff, "active" | "loginEnabled"> }) {
  return (
    <div className="flex flex-wrap gap-1.5">
      <Badge tone={staff.active ? "success" : "danger"}>{staff.active ? "Active" : "Inactive"}</Badge>
      <Badge tone={staff.loginEnabled ? "info" : "neutral"}>{staff.loginEnabled ? "Can sign in" : "No sign-in"}</Badge>
    </div>
  );
}
