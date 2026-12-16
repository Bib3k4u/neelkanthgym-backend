"use client";

import Link from "next/link";
import { useMemo, useState } from "react";
import { LuGlobe, LuUsers } from "react-icons/lu";
import { Badge, Button, Card, CardHeader, EmptyState, ErrorState, FilterSelect, ListSkeleton } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { PhotoUploader } from "@/features/media/PhotoUploader";
import { useRemoveStaffPhoto, useSetStaffPhoto, useStaffList } from "@/features/staff/hooks";
import { errorMessage } from "@/lib/api/errors";
import type { Location, Staff } from "@/lib/api/types";
import { WebsiteDetailsModal } from "./WebsiteDetailsModal";

/** Add, replace or remove the photos of the owner and the team, and choose who the website shows. */
export function TeamPhotos({ locations }: { locations: Location[] }) {
  const { can } = useAuth();
  const [filter, setFilter] = useState("");
  const [editing, setEditing] = useState<Staff | null>(null);
  const staff = useStaffList({ active: true, size: 100 }, can("STAFF_VIEW"));

  const people = useMemo(() => {
    const all = staff.data?.content ?? [];
    // The owner (a Super admin) works at every branch, so stays visible when a branch is chosen.
    const filtered = filter ? all.filter((s) => s.roles.includes("SUPER_ADMIN") || s.locationIds.includes(filter)) : all;
    return [...filtered].sort(
      (a, b) =>
        Number(b.roles.includes("SUPER_ADMIN")) - Number(a.roles.includes("SUPER_ADMIN")) ||
        Number(b.showOnWebsite) - Number(a.showOnWebsite) ||
        a.websiteOrder - b.websiteOrder ||
        (a.fullName ?? a.username).localeCompare(b.fullName ?? b.username),
    );
  }, [staff.data, filter]);

  return (
    <>
      <Card>
        <CardHeader
          title="Team photos"
          description="Photos of the owner and the coaches, shown in “Our team” on the website. Upload, replace or remove a photo, and choose who appears."
          actions={
            <div className="flex w-full flex-col gap-3 sm:w-auto sm:flex-row">
              {locations.length > 1 && (
                <FilterSelect aria-label="Filter team by location" value={filter} onChange={(e) => setFilter(e.target.value)} className="w-full sm:w-52">
                  <option value="">All locations</option>
                  {locations.map((l) => (
                    <option key={l.id} value={l.id}>
                      {l.name}
                    </option>
                  ))}
                </FilterSelect>
              )}
              {can("STAFF_MANAGE") && (
                <Link href="/staff" className="inline-flex h-10 items-center justify-center rounded-full border border-line px-5 text-sm font-semibold whitespace-nowrap hover:bg-glass">
                  Add a person in Staff
                </Link>
              )}
            </div>
          }
        />
        {!can("STAFF_VIEW") ? (
          <ErrorState message="You need permission to view staff to manage team photos. Ask the owner." />
        ) : staff.isPending ? (
          <ListSkeleton rows={3} />
        ) : staff.isError ? (
          <ErrorState message={errorMessage(staff.error)} onRetry={() => void staff.refetch()} />
        ) : people.length === 0 ? (
          <EmptyState icon={<LuUsers />} title="No team members here yet" description="Add staff first, then come back to give them a photo." />
        ) : (
          <ul className={`grid grid-cols-1 gap-4 lg:grid-cols-2 ${staff.isFetching && !staff.isPending ? "opacity-90" : ""}`}>
            {people.map((s) => (
              <MemberCard key={s.id} staff={s} locations={locations} onEdit={() => setEditing(s)} />
            ))}
          </ul>
        )}
      </Card>
      <WebsiteDetailsModal key={editing?.id ?? "none"} staff={editing} onClose={() => setEditing(null)} />
    </>
  );
}

function MemberCard({ staff, locations, onEdit }: { staff: Staff; locations: Location[]; onEdit: () => void }) {
  const setPhoto = useSetStaffPhoto(staff.id);
  const removePhoto = useRemoveStaffPhoto(staff.id);
  const name = staff.fullName ?? staff.username;
  const isOwner = staff.roles.includes("SUPER_ADMIN");
  const places = isOwner ? "Every branch" : staff.locationIds.map((id) => locations.find((l) => l.id === id)?.name).filter(Boolean).join(", ");

  return (
    <li data-testid="team-card" className="rounded-2xl border border-line bg-glass p-4 sm:p-5">
      <div className="mb-4 min-w-0">
        <p className="truncate font-semibold">{name}</p>
        <p className="mt-0.5 truncate text-xs text-muted">
          {staff.websiteTitle ? `${staff.websiteTitle} · ` : ""}
          {places || "No branch"}
        </p>
        <div className="mt-2 flex flex-wrap gap-1.5">
          {isOwner && <Badge tone="accent">Owner</Badge>}
          <Badge tone={staff.showOnWebsite ? "success" : "neutral"}>{staff.showOnWebsite ? "On website" : "Not on website"}</Badge>
          {!staff.photoUrl && <Badge tone="warning">No photo</Badge>}
        </div>
      </div>
      <PhotoUploader
        name={name}
        photoUrl={staff.photoUrl}
        showHint={false}
        onUploaded={(receipt) => setPhoto.mutateAsync(receipt)}
        onRemove={() => removePhoto.mutateAsync()}
        removing={removePhoto.isPending}
      />
      <div className="mt-4 border-t border-line pt-3">
        <Button variant="ghost" size="sm" icon={<LuGlobe className="size-4" />} onClick={onEdit}>
          Website details
        </Button>
      </div>
    </li>
  );
}
