"use client";

import { Avatar, Badge, Card, CardHeader, PageHeader } from "@/components/ui";
import { useCurrentUser } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { ProfileForm } from "@/features/profile/ProfileForm";
import { RoleBadges } from "@/features/staff/StaffBadges";
import { formatDateTime, formatPhone } from "@/lib/format";
import { PERMISSION_GROUPS } from "@/lib/permissions";

export default function ProfilePage() {
  const user = useCurrentUser();
  const { data: locations } = useLocations();
  const name = user.fullName ?? user.username;
  const granted = new Set(user.effectivePermissions);
  const placeNames = user.locationIds.map((id) => locations?.find((l) => l.id === id)?.name).filter(Boolean);

  return (
    <>
      <PageHeader
        title="My profile"
        description="Your details and what you have access to."
        actions={<Avatar name={name} photoUrl={user.photoUrl} size="lg" />}
      />

      <div className="space-y-6">
        <Card>
          <CardHeader title="Account" />
          <dl className="grid gap-5 text-sm sm:grid-cols-2 lg:grid-cols-4">
            <Item label="Username" value={`@${user.username}`} />
            <Item label="Phone" value={formatPhone(user.phone)} />
            <Item label="Email" value={user.email ?? "None"} />
            <Item label="Last sign-in" value={user.lastLoginAt ? formatDateTime(user.lastLoginAt) : "This is your first"} />
            <Item label="Roles" value={<RoleBadges roles={user.roles} />} />
            <Item label="Locations" value={user.roles.includes("SUPER_ADMIN") && placeNames.length === 0 ? "All locations" : placeNames.join(", ")} />
          </dl>
        </Card>

        <ProfileForm />

        <Card>
          <CardHeader title="What you can do" description="Set by the Super admin. Ask them if you need something changed." />
          <div className="grid gap-6 sm:grid-cols-2">
            {PERMISSION_GROUPS.map((group) => (
              <div key={group.label}>
                <h3 className="mb-2.5 text-xs font-semibold tracking-wider text-muted uppercase">{group.label}</h3>
                <ul className="flex flex-wrap gap-2">
                  {group.items.map((item) => (
                    <li key={item.key}>
                      <Badge tone={granted.has(item.key) ? "success" : "neutral"} className={granted.has(item.key) ? undefined : "opacity-60 line-through"}>
                        {item.label}
                      </Badge>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </Card>
      </div>
    </>
  );
}

function Item({ label, value }: { label: string; value: React.ReactNode }) {
  return (
    <div>
      <dt className="text-xs font-semibold tracking-wider text-muted uppercase">{label}</dt>
      <dd className="mt-1.5 font-medium break-words">{value}</dd>
    </div>
  );
}
