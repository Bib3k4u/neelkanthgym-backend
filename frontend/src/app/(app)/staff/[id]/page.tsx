"use client";

import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { LuTrash2 } from "react-icons/lu";
import {
  Avatar,
  Button,
  Card,
  CardHeader,
  ConfirmDialog,
  ErrorState,
  ListSkeleton,
  PageHeader,
  useToast,
} from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { useDeleteStaff, useStaffMember } from "@/features/staff/hooks";
import { RoleBadges, StaffStatusBadges } from "@/features/staff/StaffBadges";
import { StaffAccessForm } from "@/features/staff/StaffAccessForm";
import { StaffProfileForm } from "@/features/staff/StaffProfileForm";
import { StaffPhotoCard } from "@/features/staff/StaffPhotoCard";
import { WebsiteCard } from "@/features/staff/WebsiteCard";
import { errorMessage, isApiError } from "@/lib/api/errors";
import { formatDateTime, formatPhone } from "@/lib/format";

export default function StaffDetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const toast = useToast();
  const { can, user } = useAuth();
  const canManage = can("STAFF_MANAGE");
  const { data: staff, isPending, isError, error, refetch } = useStaffMember(id);
  const { data: locations } = useLocations();
  const remove = useDeleteStaff();
  const [confirming, setConfirming] = useState(false);

  if (isPending) {
    return (
      <Card>
        <ListSkeleton rows={4} />
      </Card>
    );
  }
  if (isError) {
    const notFound = isApiError(error) && error.status === 404;
    return (
      <>
        <PageHeader title="Staff" backHref="/staff" backLabel="All staff" />
        <Card>
          <ErrorState message={notFound ? "This staff member does not exist or is not at your location." : errorMessage(error)} onRetry={notFound ? undefined : () => void refetch()} />
        </Card>
      </>
    );
  }

  const name = staff.fullName ?? staff.username;
  const isSelf = user?.id === staff.id;

  const onDelete = async () => {
    try {
      await remove.mutateAsync(staff.id);
      toast.success(`${name} was deleted`);
      router.replace("/staff");
    } catch (e) {
      setConfirming(false);
      toast.error(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader
        title={name}
        backHref="/staff"
        backLabel="All staff"
        description={
          <span className="flex flex-wrap items-center gap-x-3 gap-y-2">
            @{staff.username}
            <StaffStatusBadges staff={staff} />
          </span>
        }
        actions={<Avatar name={name} photoUrl={staff.photoUrl} size="lg" />}
      />

      <div className="space-y-6">
        {canManage ? (
          <>
            <StaffProfileForm staff={staff} />
            <StaffAccessForm staff={staff} isSelf={isSelf} />
            <WebsiteCard key={staff.version} staff={staff} />
            <Card>
              <CardHeader
                title="Delete staff member"
                description="They lose access immediately and disappear from the team. Their past records and audit trail are kept, and their phone and email become free to reuse."
              />
              <Button variant="dangerSoft" icon={<LuTrash2 className="size-4" />} disabled={isSelf} onClick={() => setConfirming(true)}>
                Delete {name}
              </Button>
              {isSelf && <p className="mt-3 text-xs text-muted">You cannot delete your own account.</p>}
            </Card>
          </>
        ) : (
          <Card>
            <CardHeader title="Details" />
            <dl className="grid gap-5 text-sm sm:grid-cols-2">
              <Detail label="Phone" value={formatPhone(staff.phone)} />
              <Detail label="Email" value={staff.email ?? "None"} />
              <Detail label="Roles" value={<RoleBadges roles={staff.roles} />} />
              <Detail
                label="Locations"
                value={staff.locationIds.map((lid) => locations?.find((l) => l.id === lid)?.name ?? "").filter(Boolean).join(", ") || "All"}
              />
              <Detail label="Last sign-in" value={staff.lastLoginAt ? formatDateTime(staff.lastLoginAt) : "Never"} />
            </dl>
          </Card>
        )}
        {!canManage && can("WEBSITE_MANAGE") && (
          <>
            <StaffPhotoCard staff={staff} />
            <WebsiteCard key={staff.version} staff={staff} />
          </>
        )}
      </div>

      <ConfirmDialog
        open={confirming}
        onClose={() => setConfirming(false)}
        onConfirm={() => void onDelete()}
        loading={remove.isPending}
        title={`Delete ${name}?`}
        confirmLabel="Delete"
      >
        They will be signed out and lose access straight away. This cannot be undone from here.
      </ConfirmDialog>
    </>
  );
}

function Detail({ label, value }: { label: string; value: React.ReactNode }) {
  return (
    <div>
      <dt className="text-xs font-semibold tracking-wider text-muted uppercase">{label}</dt>
      <dd className="mt-1.5 font-medium">{value}</dd>
    </div>
  );
}
