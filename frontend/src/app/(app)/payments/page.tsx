"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { LuReceipt } from "react-icons/lu";
import {
  Badge,
  Button,
  Card,
  EmptyState,
  ErrorState,
  FilterDate,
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
import { useLocations } from "@/features/locations/hooks";
import {
  ALL_PAYMENT_MODES,
  PAYMENT_MODE_LABEL,
} from "@/features/people/labels";
import { usePayments } from "@/features/sales/hooks";
import { PaymentStatusBadge } from "@/features/sales/StatusBadges";
import { useStaffList } from "@/features/staff/hooks";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { cn } from "@/lib/cn";
import { errorMessage } from "@/lib/api/errors";
import type { PaymentMode, PaymentType } from "@/lib/api/types";
import {
  addDaysIso,
  formatDateTime,
  formatMoney,
  formatPhone,
  todayIso,
} from "@/lib/format";

const PAGE_SIZE = 25;
const TYPE_LABEL: Record<PaymentType, string> = {
  MEMBERSHIP: "Membership",
  TRIAL: "Day pass",
  OTHER: "Other",
};

type Range = "today" | "week" | "month" | "all" | "custom";

export default function PaymentsPage() {
  // The dashboard links here with ?mode=CASH and ?range=month, so reading the address needs a Suspense boundary.
  return (
    <Suspense>
      <PaymentsView />
    </Suspense>
  );
}

function PaymentsView() {
  const today = todayIso();
  const params = useSearchParams();
  const startRange: Range = params.get("range") === "month" ? "month" : "today";
  const [range, setRange] = useState<Range>(startRange);
  const [from, setFrom] = useState(
    startRange === "month" ? `${today.slice(0, 8)}01` : today,
  );
  const [to, setTo] = useState(today);
  const [search, setSearch] = useState("");
  const [locationId, setLocationId] = useState("");
  const [mode, setMode] = useState<PaymentMode | "">(
    ALL_PAYMENT_MODES.find((m) => m === params.get("mode")) ?? "",
  );
  const [collector, setCollector] = useState("");
  const [type, setType] = useState<PaymentType | "">("");
  const [origin, setOrigin] = useState<"" | "counter" | "imported">("");
  const [page, setPage] = useState(0);
  const q = useDebouncedValue(search.trim(), 300);

  const { data: locations = [] } = useLocations();
  const staff = useStaffList({ size: 100 });

  const pick = (next: Range) => {
    setRange(next);
    setPage(0);
    if (next === "today") {
      setFrom(today);
      setTo(today);
    } else if (next === "week") {
      setFrom(addDaysIso(today, -6));
      setTo(today);
    } else if (next === "month") {
      setFrom(`${today.slice(0, 8)}01`);
      setTo(today);
    } else if (next === "all") {
      setFrom("");
      setTo("");
    }
  };
  const reset =
    <T,>(setter: (v: T) => void) =>
    (v: T) => {
      setter(v);
      setPage(0);
    };

  const { data, isPending, isError, error, refetch, isPlaceholderData } =
    usePayments({
      q: q || undefined,
      locationId: locationId || undefined,
      mode: mode || undefined,
      collectedBy: collector || undefined,
      type: type || undefined,
      legacy: origin === "" ? undefined : origin === "imported",
      from: from || undefined,
      to: to || undefined,
      page,
      size: PAGE_SIZE,
    });

  const filtered = Boolean(
    q || locationId || mode || collector || type || origin,
  );

  return (
    <>
      <PageHeader
        title="Payments"
        description="Every payment taken at the counter, with receipts. Voided payments stay on record."
      />

      <div className="mb-6 grid grid-cols-2 gap-3 sm:gap-6 lg:grid-cols-4">
        <Card className="col-span-2 lg:col-span-1">
          <p className="text-xs font-semibold tracking-wider text-muted uppercase">
            Collected
          </p>
          <p className="mt-3 font-heading text-4xl leading-none font-semibold">
            {data ? formatMoney(data.totals.netPaise) : "—"}
          </p>
          <p className="mt-2 text-sm text-muted">
            {data
              ? `${data.totals.count} ${data.totals.count === 1 ? "entry" : "entries"} in this view`
              : " "}
          </p>
        </Card>
        {(["CASH", "UPI", "CARD"] as const).map((m) => (
          <Card key={m}>
            <p className="text-xs font-semibold tracking-wider text-muted uppercase">
              {PAYMENT_MODE_LABEL[m]}
            </p>
            <p className="mt-3 font-heading text-4xl leading-none font-semibold">
              {data ? formatMoney(data.totals.byMode[m] ?? 0) : "—"}
            </p>
          </Card>
        ))}
      </div>

      <Card>
        <div className="mb-5 grid grid-cols-2 gap-3 sm:flex sm:flex-wrap sm:items-center">
          <SearchInput
            className="col-span-2 sm:col-span-1"
            value={search}
            onChange={(e) => reset(setSearch)(e.target.value)}
            placeholder="Name, phone or receipt no."
            aria-label="Search payments"
          />
          <div
            className="col-span-2 grid grid-cols-4 rounded-xl border border-line p-0.5 sm:col-span-1 sm:inline-flex"
            role="group"
            aria-label="Date range"
          >
            {(["today", "week", "month", "all"] as const).map((r) => (
              <button
                key={r}
                type="button"
                aria-pressed={range === r}
                onClick={() => pick(r)}
                className={cn(
                  "h-9 rounded-[10px] px-2 text-sm font-semibold whitespace-nowrap transition sm:px-3",
                  range === r
                    ? "bg-accent text-ink"
                    : "text-muted hover:text-foreground",
                )}
              >
                {r === "today"
                  ? "Today"
                  : r === "week"
                    ? "7 days"
                    : r === "month"
                      ? "Month"
                      : "All time"}
              </button>
            ))}
          </div>
          <FilterDate
            aria-label="From date"
            value={from}
            max={to || undefined}
            onChange={(e) => {
              setRange("custom");
              reset(setFrom)(e.target.value);
            }}
          />
          <FilterDate
            aria-label="To date"
            value={to}
            min={from || undefined}
            onChange={(e) => {
              setRange("custom");
              reset(setTo)(e.target.value);
            }}
          />
          {locations.length > 1 && (
            <FilterSelect
              aria-label="Filter by location"
              value={locationId}
              onChange={(e) => reset(setLocationId)(e.target.value)}
            >
              <option value="">All locations</option>
              {locations.map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name}
                </option>
              ))}
            </FilterSelect>
          )}
          <FilterSelect
            aria-label="Filter by payment mode"
            value={mode}
            onChange={(e) => reset(setMode)(e.target.value as PaymentMode | "")}
          >
            <option value="">Any mode</option>
            {ALL_PAYMENT_MODES.map((m) => (
              <option key={m} value={m}>
                {PAYMENT_MODE_LABEL[m]}
              </option>
            ))}
          </FilterSelect>
          {(staff.data?.content.length ?? 0) > 0 && (
            <FilterSelect
              aria-label="Filter by collector"
              value={collector}
              onChange={(e) => reset(setCollector)(e.target.value)}
            >
              <option value="">Anyone</option>
              {staff.data?.content.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.fullName ?? s.username}
                </option>
              ))}
            </FilterSelect>
          )}
          <FilterSelect
            aria-label="Filter by type"
            value={type}
            onChange={(e) => reset(setType)(e.target.value as PaymentType | "")}
          >
            <option value="">Any type</option>
            {(Object.keys(TYPE_LABEL) as PaymentType[]).map((t) => (
              <option key={t} value={t}>
                {TYPE_LABEL[t]}
              </option>
            ))}
          </FilterSelect>
          <FilterSelect
            aria-label="Filter by origin"
            value={origin}
            onChange={(e) =>
              reset(setOrigin)(e.target.value as "" | "counter" | "imported")
            }
          >
            <option value="">All origins</option>
            <option value="counter">Counter</option>
            <option value="imported">Imported</option>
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
            icon={<LuReceipt />}
            title={
              filtered || range !== "all"
                ? "No payments here"
                : "No payments yet"
            }
            description={
              range === "today" && !filtered
                ? "Nothing has been collected today. Try a wider date range."
                : "Try a different search or clear the filters."
            }
            action={
              range !== "all" ? (
                <Button variant="secondary" onClick={() => pick("all")}>
                  Show all time
                </Button>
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
                    href={`/payments/${p.id}`}
                    className="block space-y-1.5 px-5 py-4 active:bg-foreground/[0.04] sm:px-6"
                  >
                    <span className="flex items-baseline justify-between gap-3">
                      <span className="truncate font-semibold">
                        {p.personName}
                      </span>
                      <span className="shrink-0 font-heading text-xl font-semibold tabular-nums">
                        {formatMoney(p.amountPaise)}
                      </span>
                    </span>
                    <span className="block text-sm text-muted">
                      {PAYMENT_MODE_LABEL[p.mode]}
                      {p.reference ? ` · ${p.reference}` : ""} ·{" "}
                      {p.collectedByName ?? "No collector"}
                    </span>
                    <span className="flex flex-wrap items-center gap-2 text-xs text-muted">
                      <span>{p.receiptNo ?? "Imported"}</span>
                      <span>· {formatDateTime(p.paidAt)}</span>
                      <PaymentStatusBadge status={p.status} />
                      {p.legacy && <Badge>Imported</Badge>}
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
            <div className="hidden md:block">
              <Table className="min-w-[56rem]">
                <thead>
                  <tr>
                    <Th>Receipt</Th>
                    <Th>When</Th>
                    <Th>Member</Th>
                    <Th>Mode</Th>
                    <Th>Collected by</Th>
                    <Th className="text-right">Amount</Th>
                    <Th>Status</Th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((p) => (
                    <Tr key={p.id}>
                      <Td>
                        <Link
                          href={`/payments/${p.id}`}
                          className="block font-semibold hover:text-accent-ink"
                        >
                          {p.receiptNo ?? "Imported"}
                          <span className="block text-xs font-normal text-muted">
                            {TYPE_LABEL[p.type]} · {p.locationCode}
                            {p.planName ? ` · ${p.planName}` : ""}
                          </span>
                        </Link>
                      </Td>
                      <Td className="whitespace-nowrap text-muted">
                        {formatDateTime(p.paidAt)}
                      </Td>
                      <Td>
                        <Link
                          href={`/members/${p.personId}`}
                          className="block font-medium hover:text-accent-ink"
                        >
                          {p.personName}
                          <span className="block text-xs font-normal text-muted">
                            {formatPhone(p.personPhone)}
                          </span>
                        </Link>
                      </Td>
                      <Td>
                        {PAYMENT_MODE_LABEL[p.mode]}
                        {p.reference && (
                          <span className="block text-xs text-muted">
                            {p.reference}
                          </span>
                        )}
                      </Td>
                      <Td className="text-muted">{p.collectedByName ?? "—"}</Td>
                      <Td className="text-right font-semibold tabular-nums">
                        {formatMoney(p.amountPaise)}
                        {!p.amountKnown && (
                          <span className="block text-xs font-normal text-muted">
                            estimated
                          </span>
                        )}
                      </Td>
                      <Td>
                        <span className="flex flex-wrap items-center gap-1.5">
                          <PaymentStatusBadge status={p.status} />
                          {p.legacy && <Badge>Imported</Badge>}
                        </span>
                      </Td>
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
    </>
  );
}
