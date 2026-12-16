"use client";

import Link from "next/link";
import { useState } from "react";
import {
  LuCalendarClock,
  LuCalendarX,
  LuIndianRupee,
  LuPhoneCall,
  LuUserCheck,
  LuUserPlus,
} from "react-icons/lu";
import {
  Button,
  Card,
  CardHeader,
  ErrorState,
  FilterSelect,
  ListSkeleton,
  PageHeader,
  StatCard,
  Table,
  Td,
  Th,
  Tr,
} from "@/components/ui";
import { useAuth, useCurrentUser } from "@/features/auth/AuthProvider";
import { SetupChecklist } from "@/features/dashboard/SetupChecklist";
import { useLocations } from "@/features/locations/hooks";
import { usePlans } from "@/features/plans/hooks";
import { usePeople } from "@/features/people/hooks";
import {
  ALL_PAYMENT_MODES,
  PAYMENT_MODE_LABEL,
} from "@/features/people/labels";
import { MembershipBadge } from "@/features/people/MembershipBadge";
import { useDashboard } from "@/features/sales/hooks";
import { useStaffList } from "@/features/staff/hooks";
import { errorMessage } from "@/lib/api/errors";
import type { PaymentMode, PersonSummary } from "@/lib/api/types";
import { cn } from "@/lib/cn";
import {
  addDaysIso,
  formatDate,
  formatMoney,
  formatPhone,
  todayIso,
} from "@/lib/format";

function greeting(): string {
  const hour = new Date().getHours();
  return hour < 12
    ? "Good morning"
    : hour < 17
      ? "Good afternoon"
      : "Good evening";
}

export default function DashboardPage() {
  const user = useCurrentUser();
  const { can, isSuperAdmin } = useAuth();
  const canSeeMembers = can("MEMBER_VIEW");
  const [locationId, setLocationId] = useState("");
  const [mode, setMode] = useState<PaymentMode | "">("");

  const locations = useLocations();
  const staff = useStaffList({ active: true, size: 1 });
  const plans = usePlans();
  const dash = useDashboard(locationId, mode, can("DASHBOARD_VIEW"));

  const firstName = (user.fullName ?? user.username).split(" ")[0];
  const scope = locationId ? `&locationId=${locationId}` : "";
  const multi = (locations.data?.filter((l) => l.active).length ?? 0) > 1;

  return (
    <>
      <PageHeader
        title={`${greeting()}, ${firstName}`}
        description="Who needs renewing, what was collected, and what needs a call today."
        actions={
          multi ? (
            <FilterSelect
              aria-label="Location"
              value={locationId}
              onChange={(e) => setLocationId(e.target.value)}
            >
              <option value="">All locations</option>
              {locations.data
                ?.filter((l) => l.active)
                .map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.name}
                  </option>
                ))}
            </FilterSelect>
          ) : undefined
        }
      />

      <div className="space-y-6">
        {dash.isError && (
          <Card>
            <ErrorState
              message={errorMessage(dash.error)}
              onRetry={() => void dash.refetch()}
            />
          </Card>
        )}

        {can("DASHBOARD_VIEW") && !dash.isError && (
          <>
            <div className="grid grid-cols-2 gap-3 sm:gap-6 lg:grid-cols-4">
              <StatCard
                label="Active members"
                value={dash.data?.people.activeMembers}
                hint={
                  dash.data
                    ? `${dash.data.people.newMembersThisMonth} joined this month`
                    : undefined
                }
                icon={<LuUserCheck />}
                href={`/members?membership=ACTIVE${scope}`}
                loading={dash.isPending}
              />
              <StatCard
                label={`Expiring in ${dash.data?.expiringDays ?? 7} days`}
                value={dash.data?.people.expiringSoon}
                hint="Call these to renew"
                icon={<LuCalendarClock />}
                href={`/members?membership=EXPIRING${scope}`}
                loading={dash.isPending}
              />
              <StatCard
                label="Recently expired"
                value={dash.data?.people.expiredRecently}
                hint={`Lapsed in the last ${dash.data?.recentlyExpiredDays ?? 30} days`}
                icon={<LuCalendarX />}
                href={`/members?membership=RECENT${scope}`}
                loading={dash.isPending}
              />
              <StatCard
                label="Follow-ups due"
                value={dash.data?.people.followUpsDue}
                hint={
                  dash.data
                    ? `${dash.data.people.leads} leads · ${dash.data.people.trials} trials`
                    : undefined
                }
                icon={<LuPhoneCall />}
                href={`/members?stage=LEAD${scope}`}
                loading={dash.isPending}
              />
            </div>

            {dash.data?.collections && (
              <section aria-label="Collections" className="space-y-4">
                <div className="-mx-4 overflow-x-auto px-4 sm:mx-0 sm:px-0">
                  <div
                    className="inline-flex gap-2"
                    role="group"
                    aria-label="Filter collections by payment mode"
                  >
                    {(
                      [
                        ["", "All"],
                        ...ALL_PAYMENT_MODES.map(
                          (m) => [m, PAYMENT_MODE_LABEL[m]] as const,
                        ),
                      ] as const
                    ).map(([value, label]) => {
                      const amount =
                        value === ""
                          ? undefined
                          : (dash.data?.collections?.todayByMode[value] ?? 0);
                      return (
                        <button
                          key={value || "all"}
                          type="button"
                          aria-pressed={mode === value}
                          onClick={() => setMode(value)}
                          className={cn(
                            "h-11 shrink-0 rounded-full border px-4 text-sm font-semibold whitespace-nowrap transition",
                            mode === value
                              ? "border-accent bg-accent text-ink"
                              : "border-line text-muted hover:border-foreground/30 hover:text-foreground",
                          )}
                        >
                          {label}
                          {amount !== undefined && amount > 0 && (
                            <span className="ml-2 font-normal opacity-80">
                              {formatMoney(amount)}
                            </span>
                          )}
                        </button>
                      );
                    })}
                  </div>
                </div>
                <div className={cn("grid grid-cols-2 gap-3 transition-opacity sm:gap-6", dash.isPlaceholderData && "opacity-50")}>
                  <StatCard
                    label={`Collected today${mode ? ` · ${PAYMENT_MODE_LABEL[mode]}` : ""}`}
                    value={formatMoney(dash.data.collections.todayPaise)}
                    hint={`${dash.data.collections.todayCount} ${dash.data.collections.todayCount === 1 ? "payment" : "payments"}`}
                    icon={<LuIndianRupee />}
                    href={`/payments${mode ? `?mode=${mode}` : ""}`}
                  />
                  <StatCard
                    label={`Collected this month${mode ? ` · ${PAYMENT_MODE_LABEL[mode]}` : ""}`}
                    value={formatMoney(dash.data.collections.monthPaise)}
                    hint="Net of voided payments"
                    icon={<LuUserPlus />}
                    href={`/payments?range=month${mode ? `&mode=${mode}` : ""}`}
                  />
                </div>
              </section>
            )}

            {canSeeMembers && (
              <div className="grid gap-6 xl:grid-cols-2">
                <RenewalList
                  title="Expiring soon"
                  description="Soonest first. Open a member to renew."
                  empty="Nobody is expiring in this window."
                  locationId={locationId}
                  from={todayIso()}
                  to={addDaysIso(todayIso(), dash.data?.expiringDays ?? 7)}
                  moreHref={`/members?membership=EXPIRING${scope}`}
                  ready={!!dash.data}
                />
                <RenewalList
                  title="Recently expired"
                  description="Most recent first. These are the easiest to win back."
                  empty="Nobody has lapsed recently."
                  locationId={locationId}
                  from={addDaysIso(
                    todayIso(),
                    -(dash.data?.recentlyExpiredDays ?? 30),
                  )}
                  to={addDaysIso(todayIso(), -1)}
                  moreHref={`/members?membership=RECENT${scope}`}
                  ready={!!dash.data}
                  newestFirst
                />
              </div>
            )}

            {dash.data && dash.data.locations.length > 1 && !locationId && (
              <Card>
                <CardHeader title="By location" />
                <ul className="-mx-5 divide-y divide-line border-t border-line md:hidden sm:-mx-6">
                  {dash.data.locations.map((l) => (
                    <li key={l.locationId} className="px-5 py-4 sm:px-6">
                      <p className="flex items-baseline justify-between gap-3 font-semibold">
                        {l.name}
                        {l.todayPaise !== undefined && (
                          <span className="font-heading text-xl tabular-nums">
                            {formatMoney(l.todayPaise)}
                          </span>
                        )}
                      </p>
                      <p className="mt-1 text-sm text-muted">
                        {l.people.activeMembers} active ·{" "}
                        {l.people.expiringSoon} expiring ·{" "}
                        {l.people.expiredRecently} expired · {l.people.leads}{" "}
                        leads
                      </p>
                    </li>
                  ))}
                </ul>
                <div className="hidden md:block">
                  <Table className="min-w-[44rem]">
                    <thead>
                      <tr>
                        <Th>Location</Th>
                        <Th className="text-right">Active</Th>
                        <Th className="text-right">Expiring</Th>
                        <Th className="text-right">Expired (30d)</Th>
                        <Th className="text-right">Leads</Th>
                        {dash.data.locations.some(
                          (l) => l.todayPaise !== undefined,
                        ) && (
                          <Th className="text-right">
                            Today{mode ? ` (${PAYMENT_MODE_LABEL[mode]})` : ""}
                          </Th>
                        )}
                      </tr>
                    </thead>
                    <tbody>
                      {dash.data.locations.map((l) => (
                        <Tr key={l.locationId}>
                          <Td className="font-semibold">{l.name}</Td>
                          <Td className="text-right tabular-nums">
                            {l.people.activeMembers}
                          </Td>
                          <Td className="text-right tabular-nums">
                            {l.people.expiringSoon}
                          </Td>
                          <Td className="text-right tabular-nums">
                            {l.people.expiredRecently}
                          </Td>
                          <Td className="text-right tabular-nums">
                            {l.people.leads}
                          </Td>
                          {l.todayPaise !== undefined && (
                            <Td className="text-right tabular-nums">
                              {formatMoney(l.todayPaise)}
                            </Td>
                          )}
                        </Tr>
                      ))}
                    </tbody>
                  </Table>
                </div>
              </Card>
            )}
          </>
        )}

        {isSuperAdmin && locations.data && plans.data && staff.data && (
          <SetupChecklist
            locations={locations.data}
            plans={plans.data}
            staffCount={staff.data.totalElements}
          />
        )}
      </div>
    </>
  );
}

function RenewalList({
  title,
  description,
  empty,
  locationId,
  from,
  to,
  moreHref,
  ready,
  newestFirst,
}: {
  title: string;
  description: string;
  empty: string;
  locationId: string;
  from: string;
  to: string;
  moreHref: string;
  ready: boolean;
  newestFirst?: boolean;
}) {
  const { data, isPending, isError, error, refetch } = usePeople({
    stage: "MEMBER",
    locationId: locationId || undefined,
    expiryFrom: from,
    expiryTo: to,
    sort: newestFirst ? "EXPIRY_DESC" : "EXPIRY",
    size: 8,
  });

  return (
    <Card>
      <CardHeader
        title={title}
        description={description}
        actions={
          <Link
            href={moreHref}
            className="text-sm font-semibold text-muted hover:text-foreground"
          >
            See all
          </Link>
        }
      />
      {!ready || isPending ? (
        <ListSkeleton rows={4} />
      ) : isError ? (
        <ErrorState
          message={errorMessage(error)}
          onRetry={() => void refetch()}
        />
      ) : data.content.length === 0 ? (
        <p className="py-6 text-center text-sm text-muted">{empty}</p>
      ) : (
        <ul className="divide-y divide-line">
          {data.content.map((p) => (
            <RenewalRow key={p.id} person={p} />
          ))}
          {data.totalElements > data.content.length && (
            <li className="pt-3 text-sm text-muted">
              and {data.totalElements - data.content.length} more
            </li>
          )}
        </ul>
      )}
    </Card>
  );
}

function RenewalRow({ person: p }: { person: PersonSummary }) {
  const { can } = useAuth();
  return (
    <li className="flex flex-wrap items-center justify-between gap-3 py-3">
      <div className="min-w-0">
        <Link
          href={`/members/${p.id}`}
          className="block truncate font-semibold hover:text-accent-ink"
        >
          {p.fullName}
        </Link>
        <p className="truncate text-sm text-muted">
          {formatPhone(p.phone)}
          {p.planName ? ` · ${p.planName}` : ""}
          {p.paidUntil ? ` · until ${formatDate(p.paidUntil)}` : ""}
        </p>
      </div>
      <div className="flex items-center gap-2">
        <MembershipBadge standing={p.standing} daysLeft={p.daysLeft} />
        {can("MEMBERSHIP_SELL") && (
          <Link href={`/members/${p.id}?sell=1`}>
            <Button variant="secondary" size="sm" tabIndex={-1}>
              Renew
            </Button>
          </Link>
        )}
      </div>
    </li>
  );
}
