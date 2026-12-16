"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { LuBellRing, LuContact, LuPlus, LuTrash2 } from "react-icons/lu";
import {
  Avatar,
  Badge,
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
import { DeletePersonDialog } from "@/features/people/DeletePersonDialog";
import { useLocations } from "@/features/locations/hooks";
import { usePeople, useTrainerOptions } from "@/features/people/hooks";
import {
  ALL_SOURCES,
  ALL_STAGES,
  FOLLOW_UP_LABEL,
  FOLLOW_UP_TONE,
  SOURCE_LABEL,
  STAGE_LABEL,
  STAGE_TONE,
} from "@/features/people/labels";
import { MembershipBadge } from "@/features/people/MembershipBadge";
import { PersonFormModal } from "@/features/people/PersonFormModal";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { cn } from "@/lib/cn";
import { errorMessage } from "@/lib/api/errors";
import type { PeopleSort } from "@/lib/api/people";
import type { LeadSource, PersonStage } from "@/lib/api/types";
import { addDaysIso, formatDate, formatPhone, todayIso } from "@/lib/format";

const PAGE_SIZE = 20;

type MembershipFilter =
  "" | "ACTIVE" | "EXPIRING" | "RECENT" | "EXPIRED" | "NONE";
const MEMBERSHIP_FILTERS: { value: MembershipFilter; label: string }[] = [
  { value: "", label: "Membership" },
  { value: "ACTIVE", label: "Active" },
  { value: "EXPIRING", label: "Expiring in 7 days" },
  { value: "RECENT", label: "Expired in last 30 days" },
  { value: "EXPIRED", label: "Expired (all)" },
  { value: "NONE", label: "No plan yet" },
];

/** Turns the membership choice into the API's filters. */
function membershipParams(filter: MembershipFilter, today: string) {
  switch (filter) {
    case "ACTIVE":
      return { standing: "ACTIVE" as const };
    case "EXPIRED":
      return { standing: "EXPIRED" as const };
    case "NONE":
      return { standing: "NONE" as const };
    case "EXPIRING":
      return { expiryFrom: today, expiryTo: addDaysIso(today, 7) };
    case "RECENT":
      return {
        expiryFrom: addDaysIso(today, -30),
        expiryTo: addDaysIso(today, -1),
      };
    default:
      return {};
  }
}

export default function MembersPage() {
  // useSearchParams needs a Suspense boundary; the dashboard links here with ?membership=EXPIRING and similar.
  return (
    <Suspense>
      <MembersView />
    </Suspense>
  );
}

function MembersView() {
  const params = useSearchParams();
  const initialMembership = (params.get("membership") ??
    "") as MembershipFilter;
  const initialStage = (params.get("stage") ?? "") as PersonStage | "";
  const initialLocation = params.get("locationId") ?? "";
  const { can } = useAuth();
  const canAdd = can("MEMBER_CREATE") || can("LEAD_MANAGE");
  const seesEveryone = can("MEMBER_VIEW");
  const [search, setSearch] = useState("");
  const [stage, setStage] = useState<PersonStage | "">(initialStage);
  const [membership, setMembership] = useState<MembershipFilter>(
    MEMBERSHIP_FILTERS.some((f) => f.value === initialMembership)
      ? initialMembership
      : "",
  );
  const [locationId, setLocationId] = useState(initialLocation);
  const [trainerId, setTrainerId] = useState("");
  const [source, setSource] = useState<LeadSource | "">("");
  const [dueOnly, setDueOnly] = useState(false);
  const [sort, setSort] = useState<PeopleSort>(
    initialMembership &&
      initialMembership !== "NONE" &&
      initialMembership !== "ACTIVE"
      ? "EXPIRY"
      : "RECENT",
  );
  const [page, setPage] = useState(0);
  const [adding, setAdding] = useState(false);
  const [deleting, setDeleting] = useState<{
    id: string;
    fullName: string;
  } | null>(null);
  const q = useDebouncedValue(search.trim(), 300);

  const { data: locations = [] } = useLocations();
  const locationCode = (id: string) =>
    locations.find((l) => l.id === id)?.code ?? "?";
  // Trainers are listed per location, so the trainer filter appears once there is one location to look at.
  const trainerScope =
    locationId || (locations.length === 1 ? (locations[0]?.id ?? "") : "");
  const trainers = useTrainerOptions(
    seesEveryone && can("MEMBER_UPDATE") ? trainerScope : "",
  );

  const { data, isPending, isError, error, refetch, isPlaceholderData } =
    usePeople({
      q: q || undefined,
      stage: stage || undefined,
      locationId: locationId || undefined,
      trainerId: trainerId || undefined,
      source: source || undefined,
      followUpDue: dueOnly || undefined,
      ...membershipParams(membership, todayIso()),
      sort,
      page,
      size: PAGE_SIZE,
    });

  const filtered = Boolean(
    q || stage || locationId || trainerId || source || dueOnly || membership,
  );
  const reset =
    <T,>(setter: (v: T) => void) =>
    (v: T) => {
      setter(v);
      setPage(0);
    };
  const today = todayIso();

  return (
    <>
      <PageHeader
        title="Members"
        description={
          seesEveryone
            ? "Leads, trials and members in one list. Search by name or phone number."
            : "The members assigned to you."
        }
        actions={
          canAdd && (
            <Button
              icon={<LuPlus className="size-4" />}
              onClick={() => setAdding(true)}
            >
              Add person
            </Button>
          )
        }
      />

      <Card>
        <div className="mb-5 grid grid-cols-2 gap-3 sm:flex sm:flex-wrap sm:items-center">
          <SearchInput
            className="col-span-2 sm:col-span-1"
            value={search}
            onChange={(e) => reset(setSearch)(e.target.value)}
            placeholder="Search name or phone"
            aria-label="Search people"
          />
          <FilterSelect
            aria-label="Filter by stage"
            value={stage}
            onChange={(e) =>
              reset(setStage)(e.target.value as PersonStage | "")
            }
          >
            <option value="">All stages</option>
            {ALL_STAGES.map((s) => (
              <option key={s} value={s}>
                {STAGE_LABEL[s]}
              </option>
            ))}
          </FilterSelect>
          <FilterSelect
            aria-label="Filter by membership"
            value={membership}
            onChange={(e) =>
              reset(setMembership)(e.target.value as MembershipFilter)
            }
          >
            {MEMBERSHIP_FILTERS.map((f) => (
              <option key={f.value} value={f.value}>
                {f.label}
              </option>
            ))}
          </FilterSelect>
          {locations.length > 1 && seesEveryone && (
            <FilterSelect
              aria-label="Filter by location"
              value={locationId}
              onChange={(e) => {
                setLocationId(e.target.value);
                setTrainerId("");
                setPage(0);
              }}
            >
              <option value="">All locations</option>
              {locations.map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name}
                </option>
              ))}
            </FilterSelect>
          )}
          {trainerScope !== "" && (trainers.data?.length ?? 0) > 0 && (
            <FilterSelect
              aria-label="Filter by trainer"
              value={trainerId}
              onChange={(e) => reset(setTrainerId)(e.target.value)}
            >
              <option value="">All trainers</option>
              {trainers.data?.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name}
                </option>
              ))}
            </FilterSelect>
          )}
          <FilterSelect
            aria-label="Filter by source"
            value={source}
            onChange={(e) =>
              reset(setSource)(e.target.value as LeadSource | "")
            }
          >
            <option value="">Any source</option>
            {ALL_SOURCES.map((s) => (
              <option key={s} value={s}>
                {SOURCE_LABEL[s]}
              </option>
            ))}
          </FilterSelect>
          <FilterSelect
            aria-label="Sort"
            value={sort}
            onChange={(e) => reset(setSort)(e.target.value as PeopleSort)}
          >
            <option value="RECENT">Newest first</option>
            <option value="NAME">Name A–Z</option>
            <option value="FOLLOW_UP">Follow-up date</option>
            <option value="EXPIRY">Expiry date</option>
          </FilterSelect>
          <button
            type="button"
            aria-pressed={dueOnly}
            onClick={() => reset(setDueOnly)(!dueOnly)}
            className={cn(
              "inline-flex h-10 items-center justify-center gap-2 rounded-xl border px-3.5 text-sm font-semibold whitespace-nowrap transition",
              dueOnly
                ? "border-accent-ink/60 bg-accent/15 text-accent-ink"
                : "border-line text-muted hover:bg-glass hover:text-foreground",
            )}
          >
            <LuBellRing className="size-4" aria-hidden />
            Follow-ups due
          </button>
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
            icon={<LuContact />}
            title={
              filtered
                ? "Nobody matches these filters"
                : seesEveryone
                  ? "No one here yet"
                  : "No members assigned to you yet"
            }
            description={
              filtered
                ? "Try a different search or clear the filters."
                : seesEveryone
                  ? "Add the first lead or member to get started."
                  : "Members assigned to you by an admin will show up here."
            }
            action={
              !filtered && canAdd ? (
                <Button onClick={() => setAdding(true)}>Add person</Button>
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
              {data.content.map((p) => (
                <li key={p.id}>
                  <Link
                    href={`/members/${p.id}`}
                    className="flex items-start gap-3 px-5 py-4 active:bg-foreground/[0.04] sm:px-6"
                  >
                    <Avatar name={p.fullName} />
                    <span className="min-w-0 flex-1 space-y-1.5">
                      <span className="flex items-center justify-between gap-2">
                        <span className="truncate font-semibold">
                          {p.fullName}
                        </span>
                        <Badge tone={STAGE_TONE[p.stage]}>
                          {STAGE_LABEL[p.stage]}
                        </Badge>
                      </span>
                      <span className="block text-sm text-muted">
                        {formatPhone(p.phone)} · {locationCode(p.locationId)}
                      </span>
                      {(p.stage === "MEMBER" || p.paidUntil) && (
                        <span className="flex flex-wrap items-center gap-x-2 gap-y-1">
                          <MembershipBadge
                            standing={p.standing}
                            daysLeft={p.daysLeft}
                          />
                          {p.planName && (
                            <span className="text-xs text-muted">
                              {p.planName}
                              {p.paidUntil
                                ? ` · until ${formatDate(p.paidUntil)}`
                                : ""}
                            </span>
                          )}
                        </span>
                      )}
                      {p.followUpStatus &&
                        (p.stage === "LEAD" || p.stage === "TRIAL") && (
                          <span className="flex flex-wrap items-center gap-2">
                            <Badge tone={FOLLOW_UP_TONE[p.followUpStatus]}>
                              {FOLLOW_UP_LABEL[p.followUpStatus]}
                            </Badge>
                            {p.followUpDate && (
                              <span
                                className={cn(
                                  "text-xs",
                                  p.followUpDate <= today
                                    ? "font-semibold text-warning"
                                    : "text-muted",
                                )}
                              >
                                {p.followUpDate === today
                                  ? "Follow up today"
                                  : `Follow up ${formatDate(p.followUpDate)}`}
                              </span>
                            )}
                          </span>
                        )}
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
            <div className="hidden md:block">
              <Table>
                <thead>
                  <tr>
                    <Th>Name</Th>
                    <Th>Stage</Th>
                    <Th>Location</Th>
                    <Th>Trainer</Th>
                    <Th>Membership</Th>
                    <Th>Follow-up</Th>
                    {can("MEMBER_DELETE") && (
                      <Th className="w-12">
                        <span className="sr-only">Delete</span>
                      </Th>
                    )}
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((p) => (
                    <Tr key={p.id}>
                      <Td>
                        <Link
                          href={`/members/${p.id}`}
                          className="flex items-center gap-3 font-semibold hover:text-accent-ink"
                        >
                          <Avatar name={p.fullName} />
                          <span className="min-w-0">
                            <span className="block truncate">{p.fullName}</span>
                            <span className="block text-xs font-normal text-muted">
                              {formatPhone(p.phone)}
                            </span>
                          </span>
                        </Link>
                      </Td>
                      <Td>
                        <Badge tone={STAGE_TONE[p.stage]}>
                          {STAGE_LABEL[p.stage]}
                        </Badge>
                      </Td>
                      <Td className="text-muted">
                        {locationCode(p.locationId)}
                      </Td>
                      <Td className="text-muted">{p.trainerName ?? "—"}</Td>
                      <Td>
                        {p.stage === "MEMBER" || p.paidUntil ? (
                          <span className="flex flex-col items-start gap-1">
                            <MembershipBadge
                              standing={p.standing}
                              daysLeft={p.daysLeft}
                            />
                            {p.planName && (
                              <span className="text-xs text-muted">
                                {p.planName}
                                {p.paidUntil
                                  ? ` · until ${formatDate(p.paidUntil)}`
                                  : ""}
                              </span>
                            )}
                          </span>
                        ) : (
                          <span className="text-muted">—</span>
                        )}
                      </Td>
                      <Td>
                        {p.followUpStatus &&
                        (p.stage === "LEAD" || p.stage === "TRIAL") ? (
                          <span className="flex flex-col items-start gap-1">
                            <Badge tone={FOLLOW_UP_TONE[p.followUpStatus]}>
                              {FOLLOW_UP_LABEL[p.followUpStatus]}
                            </Badge>
                            {p.followUpDate && (
                              <span
                                className={cn(
                                  "text-xs",
                                  p.followUpDate <= today
                                    ? "font-semibold text-warning"
                                    : "text-muted",
                                )}
                              >
                                {p.followUpDate === today
                                  ? "Today"
                                  : formatDate(p.followUpDate)}
                              </span>
                            )}
                          </span>
                        ) : (
                          <span className="text-muted">—</span>
                        )}
                      </Td>
                      {can("MEMBER_DELETE") && (
                        <Td className="text-right">
                          <button
                            type="button"
                            aria-label={`Delete ${p.fullName}`}
                            onClick={() =>
                              setDeleting({ id: p.id, fullName: p.fullName })
                            }
                            className="rounded-lg p-2 text-muted transition hover:bg-danger/10 hover:text-danger"
                          >
                            <LuTrash2 className="size-4" />
                          </button>
                        </Td>
                      )}
                    </Tr>
                  ))}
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

      <DeletePersonDialog person={deleting} onClose={() => setDeleting(null)} />
      <PersonFormModal open={adding} onClose={() => setAdding(false)} />
    </>
  );
}
