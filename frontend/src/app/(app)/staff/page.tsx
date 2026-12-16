"use client";

import Link from "next/link";
import { useState } from "react";
import { LuPlus, LuTrash2, LuUsers } from "react-icons/lu";
import {
  Avatar,
  Button,
  Card,
  EmptyState,
  ErrorState,
  FilterSelect,
  ListSkeleton,
  PageHeader,
  Pagination,
  SearchInput,
  Table,
  Td,
  Th,
  Tr,
} from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { DeleteStaffDialog } from "@/features/staff/DeleteStaffDialog";
import { useStaffList } from "@/features/staff/hooks";
import { RoleBadges, StaffStatusBadges } from "@/features/staff/StaffBadges";
import { StaffFormModal } from "@/features/staff/StaffFormModal";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { errorMessage } from "@/lib/api/errors";
import type { Role } from "@/lib/api/types";
import { formatPhone } from "@/lib/format";
import { ALL_ROLES, ROLE_LABEL } from "@/lib/permissions";

const PAGE_SIZE = 20;

export default function StaffPage() {
  const { can, user } = useAuth();
  const canManage = can("STAFF_MANAGE");
  const [search, setSearch] = useState("");
  const [role, setRole] = useState<Role | "">("");
  const [status, setStatus] = useState<"" | "active" | "inactive">("");
  const [page, setPage] = useState(0);
  const [adding, setAdding] = useState(false);
  const [deleting, setDeleting] = useState<{ id: string; name: string } | null>(
    null,
  );
  const q = useDebouncedValue(search.trim(), 300);
  const { data: locations } = useLocations();
  const locationName = (id: string) =>
    locations?.find((l) => l.id === id)?.code ?? "?";

  const { data, isPending, isError, error, refetch, isPlaceholderData } =
    useStaffList({
      q: q || undefined,
      role: role || undefined,
      active: status === "" ? undefined : status === "active",
      page,
      size: PAGE_SIZE,
    });

  const resetPage =
    <T,>(setter: (v: T) => void) =>
    (v: T) => {
      setter(v);
      setPage(0);
    };

  return (
    <>
      <PageHeader
        title="Staff"
        description="Everyone who works at the gym. Control who can sign in and what each person can do."
        actions={
          canManage && (
            <Button
              icon={<LuPlus className="size-4" />}
              onClick={() => setAdding(true)}
            >
              Add staff
            </Button>
          )
        }
      />

      <Card>
        <div className="mb-5 grid grid-cols-2 gap-3 sm:flex sm:flex-wrap sm:items-center">
          <SearchInput
            className="col-span-2 sm:col-span-1"
            value={search}
            onChange={(e) => resetPage(setSearch)(e.target.value)}
            placeholder="Search name, username or phone"
            aria-label="Search staff"
          />
          <FilterSelect
            aria-label="Filter by role"
            value={role}
            onChange={(e) => resetPage(setRole)(e.target.value as Role | "")}
          >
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
            onChange={(e) =>
              resetPage(setStatus)(e.target.value as "" | "active" | "inactive")
            }
          >
            <option value="">Any status</option>
            <option value="active">Active</option>
            <option value="inactive">Inactive</option>
          </FilterSelect>
        </div>

        {isPending ? (
          <ListSkeleton />
        ) : isError ? (
          <ErrorState
            message={errorMessage(error)}
            onRetry={() => void refetch()}
          />
        ) : data.content.length === 0 ? (
          <EmptyState
            icon={<LuUsers />}
            title={
              q || role || status
                ? "No staff match these filters"
                : "No staff yet"
            }
            description={
              q || role || status
                ? "Try a different search or clear the filters."
                : "Add the first team member to get started."
            }
            action={
              !q && !role && !status && canManage ? (
                <Button onClick={() => setAdding(true)}>Add staff</Button>
              ) : undefined
            }
          />
        ) : (
          <div
            className={
              isPlaceholderData ? "opacity-60 transition-opacity" : undefined
            }
          >
            <ul className="-mx-5 divide-y divide-line border-t border-line md:hidden sm:-mx-6">
              {data.content.map((s) => {
                const name = s.fullName ?? s.username;
                return (
                  <li key={s.id}>
                    <Link
                      href={`/staff/${s.id}`}
                      className="flex items-start gap-3 px-5 py-4 active:bg-foreground/[0.04] sm:px-6"
                    >
                      <Avatar name={name} photoUrl={s.photoUrl} />
                      <span className="min-w-0 flex-1 space-y-1.5">
                        <span className="block truncate font-semibold">
                          {name}
                        </span>
                        <span className="block text-sm text-muted">
                          {s.phone ? `${formatPhone(s.phone)} · ` : ""}@{s.username}
                        </span>
                        <span className="flex flex-wrap items-center gap-1.5">
                          <RoleBadges roles={s.roles} />
                          <StaffStatusBadges staff={s} />
                        </span>
                        <span className="block text-xs text-muted">
                          {s.roles.includes("SUPER_ADMIN") &&
                          s.locationIds.length === 0
                            ? "All locations"
                            : s.locationIds.map(locationName).join(", ")}
                        </span>
                      </span>
                    </Link>
                  </li>
                );
              })}
            </ul>
            <div className="hidden md:block">
              <Table>
                <thead>
                  <tr>
                    <Th>Name</Th>
                    <Th>Contact</Th>
                    <Th>Roles</Th>
                    <Th>Locations</Th>
                    <Th>Status</Th>
                    {canManage && (
                      <Th className="w-12">
                        <span className="sr-only">Delete</span>
                      </Th>
                    )}
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((s) => {
                    const name = s.fullName ?? s.username;
                    return (
                      <Tr key={s.id}>
                        <Td>
                          <Link
                            href={`/staff/${s.id}`}
                            className="flex items-center gap-3 font-semibold hover:text-accent-ink"
                          >
                            <Avatar name={name} photoUrl={s.photoUrl} />
                            <span className="min-w-0">
                              <span className="block truncate">{name}</span>
                              <span className="block text-xs font-normal text-muted">
                                @{s.username}
                              </span>
                            </span>
                          </Link>
                        </Td>
                        <Td>
                          <span className="block">{formatPhone(s.phone)}</span>
                          <span className="block text-xs text-muted">
                            {s.email ?? "No email"}
                          </span>
                        </Td>
                        <Td>
                          <RoleBadges roles={s.roles} />
                        </Td>
                        <Td className="text-muted">
                          {s.roles.includes("SUPER_ADMIN") &&
                          s.locationIds.length === 0
                            ? "All"
                            : s.locationIds.map(locationName).join(", ")}
                        </Td>
                        <Td>
                          <StaffStatusBadges staff={s} />
                        </Td>
                        {canManage && (
                          <Td className="text-right">
                            {s.id !== user?.id && (
                              <button
                                type="button"
                                aria-label={`Delete ${name}`}
                                onClick={() => setDeleting({ id: s.id, name })}
                                className="rounded-lg p-2 text-muted transition hover:bg-danger/10 hover:text-danger"
                              >
                                <LuTrash2 className="size-4" />
                              </button>
                            )}
                          </Td>
                        )}
                      </Tr>
                    );
                  })}
                </tbody>
              </Table>
            </div>
            <Pagination
              page={data.page}
              size={data.size}
              totalElements={data.totalElements}
              totalPages={data.totalPages}
              onChange={setPage}
            />
          </div>
        )}
      </Card>

      <DeleteStaffDialog staff={deleting} onClose={() => setDeleting(null)} />
      <StaffFormModal open={adding} onClose={() => setAdding(false)} />
    </>
  );
}
