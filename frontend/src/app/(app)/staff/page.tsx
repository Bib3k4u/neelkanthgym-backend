"use client";

import { useMemo, useState } from "react";
import { LuPlus, LuUsers } from "react-icons/lu";
import {
  Button,
  Card,
  EmptyState,
  ErrorState,
  FilterSelect,
  ListSkeleton,
  PageHeader,
  SearchInput,
} from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { DeleteStaffDialog } from "@/features/staff/DeleteStaffDialog";
import { useStaffList } from "@/features/staff/hooks";
import { byWebsiteOrder, StaffBranchList } from "@/features/staff/StaffBranchList";
import { StaffFormModal } from "@/features/staff/StaffFormModal";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { errorMessage } from "@/lib/api/errors";
import type { Role } from "@/lib/api/types";
import { ALL_ROLES, ROLE_LABEL } from "@/lib/permissions";

/** The API's largest page: more than this many staff would need paging again. */
const ALL_STAFF = 100;

export default function StaffPage() {
  const { can, user } = useAuth();
  const canManage = can("STAFF_MANAGE");
  const canOrder = can("WEBSITE_MANAGE");
  const [search, setSearch] = useState("");
  const [role, setRole] = useState<Role | "">("");
  const [status, setStatus] = useState<"" | "active" | "inactive">("");
  const [adding, setAdding] = useState(false);
  const [deleting, setDeleting] = useState<{ id: string; name: string } | null>(null);
  const q = useDebouncedValue(search.trim(), 300);
  const { data: locations } = useLocations();

  const { data, isPending, isError, error, refetch, isPlaceholderData } = useStaffList({
    q: q || undefined,
    role: role || undefined,
    active: status === "" ? undefined : status === "active",
    page: 0,
    size: ALL_STAFF,
  });

  const filtering = Boolean(q || role || status);

  // One section per branch (a person who works at two branches is in both), then anyone with no branch.
  const sections = useMemo(() => {
    const everyone = data?.content ?? [];
    const branches = [...(locations ?? [])]
      .filter((l) => l.active)
      .sort((a, b) => a.name.localeCompare(b.name))
      .map((l) => ({
        id: l.id,
        title: l.name,
        subtitle: undefined as string | undefined,
        staff: everyone.filter((s) => s.locationIds.includes(l.id)).sort(byWebsiteOrder),
      }));
    const noBranch = everyone.filter((s) => s.locationIds.length === 0).sort(byWebsiteOrder);
    const all = [
      ...branches,
      { id: "all", title: "All branches", subtitle: "Owner and head office", staff: noBranch },
    ];
    return all.filter((s) => s.staff.length > 0);
  }, [data, locations]);

  return (
    <>
      <PageHeader
        title="Staff"
        description="Everyone who works at the gym, by branch. Control who can sign in and what each person can do."
        actions={
          canManage && (
            <Button icon={<LuPlus className="size-4" />} onClick={() => setAdding(true)}>
              Add staff
            </Button>
          )
        }
      />

      <Card className="mb-6">
        <div className="grid grid-cols-2 gap-3 sm:flex sm:flex-wrap sm:items-center">
          <SearchInput
            className="col-span-2 sm:col-span-1"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search name, username or phone"
            aria-label="Search staff"
          />
          <FilterSelect aria-label="Filter by role" value={role} onChange={(e) => setRole(e.target.value as Role | "")}>
            <option value="">All roles</option>
            {ALL_ROLES.map((r) => (
              <option key={r} value={r}>
                {ROLE_LABEL[r]}
              </option>
            ))}
          </FilterSelect>
          <FilterSelect
            aria-label="Filter by status"
            value={status}
            onChange={(e) => setStatus(e.target.value as "" | "active" | "inactive")}
          >
            <option value="">Any status</option>
            <option value="active">Active</option>
            <option value="inactive">Inactive</option>
          </FilterSelect>
        </div>
        {canOrder && (
          <p className="mt-4 text-sm text-muted">
            {filtering
              ? "Clear the search and filters to change the order people appear in on the website."
              : "Drag the handle to change the order people appear in on neelkanthgym.in. The first person is shown first at that branch."}
          </p>
        )}
      </Card>

      {isPending ? (
        <ListSkeleton />
      ) : isError ? (
        <ErrorState message={errorMessage(error)} onRetry={() => void refetch()} />
      ) : sections.length === 0 ? (
        <EmptyState
          icon={<LuUsers />}
          title={filtering ? "No staff match these filters" : "No staff yet"}
          description={filtering ? "Try a different search or clear the filters." : "Add the first team member to get started."}
          action={!filtering && canManage ? <Button onClick={() => setAdding(true)}>Add staff</Button> : undefined}
        />
      ) : (
        <div className={isPlaceholderData ? "space-y-8 opacity-60 transition-opacity" : "space-y-8"}>
          {sections.map((section) => (
            <StaffBranchList
              // a fresh copy whenever the saved order changes, so the list never drifts from the server
              key={`${section.id}:${section.staff.map((s) => `${s.id}.${s.websiteOrder}.${s.version}`).join(",")}`}
              title={section.title}
              subtitle={section.subtitle}
              staff={section.staff}
              canReorder={canOrder && !filtering}
              canDelete={canManage}
              meId={user?.id}
              onDelete={setDeleting}
            />
          ))}
        </div>
      )}

      <DeleteStaffDialog staff={deleting} onClose={() => setDeleting(null)} />
      <StaffFormModal open={adding} onClose={() => setAdding(false)} />
    </>
  );
}
