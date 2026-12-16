"use client";

import Link from "next/link";
import {
  useMemo,
  useRef,
  useState,
  type ClipboardEvent,
  type KeyboardEvent,
  type ReactNode,
} from "react";
import {
  LuCircleAlert,
  LuCircleCheck,
  LuClipboardPaste,
  LuFileUp,
  LuPlus,
  LuTrash2,
  LuUndo2,
} from "react-icons/lu";
import {
  Badge,
  Button,
  Card,
  CardHeader,
  ConfirmDialog,
  ErrorState,
  FilterSelect,
  FormError,
  ListSkeleton,
  Modal,
  PageHeader,
  Switch,
  Table,
  Td,
  TextareaField,
  Th,
  Tr,
  useToast,
} from "@/components/ui";
import { useAuth, useCurrentUser } from "@/features/auth/AuthProvider";
import {
  COLUMNS,
  MAX_ROWS,
  MODE_CHOICES,
  NAME_MAX,
  canonicalMode,
  cleanPhone,
  emptyRow,
  isBlankRow,
  matchPlan,
  parseDate,
  parseTable,
  tableToRows,
  type Column,
} from "@/features/import/parse";
import { useLocations } from "@/features/locations/hooks";
import { useLocationPricing } from "@/features/plans/hooks";
import {
  useImportCommit,
  useImportDryRun,
  useImportHistory,
  useRollbackImport,
} from "@/features/sales/hooks";
import { useStaffList } from "@/features/staff/hooks";
import { cn } from "@/lib/cn";
import { errorMessage } from "@/lib/api/errors";
import type {
  ImportBatch,
  ImportRowInput,
  ImportRowResult,
  OfferedPlan,
} from "@/lib/api/types";
import {
  addDaysIso,
  formatDate,
  formatDateTime,
  formatMoney,
  todayIso,
} from "@/lib/format";

interface GridRow {
  key: number;
  data: ImportRowInput;
}

let lastKey = 0;
const newKey = () => ++lastKey;

// On a phone each member is a card of big, labelled fields; from the lg breakpoint they line up as spreadsheet rows.
const cell =
  "h-11 w-full min-w-0 max-w-full rounded-xl border border-line bg-glass px-3 text-base outline-none transition focus:border-accent lg:h-9 lg:rounded-lg lg:border-transparent lg:bg-transparent lg:px-2 lg:text-sm lg:hover:border-line lg:focus:bg-glass";
const GRID =
  "lg:grid lg:grid-cols-[1.75rem_minmax(9rem,1.5fr)_minmax(7.5rem,1fr)_minmax(7rem,1fr)_minmax(8rem,1fr)_minmax(8rem,1.1fr)_minmax(6.5rem,0.8fr)_2.25rem] lg:items-center lg:gap-1";

export default function ImportPage() {
  const user = useCurrentUser();
  const { can } = useAuth();
  const toast = useToast();
  const me = user.fullName ?? user.username;

  const { data: locations = [] } = useLocations();
  const open = locations.filter((l) => l.active);
  const [picked, setPicked] = useState("");
  const locationId = picked || open[0]?.id || "";
  const location = open.find((l) => l.id === locationId);

  const pricing = useLocationPricing(locationId, locationId !== "");
  const plans = useMemo(() => pricing.data?.plans ?? [], [pricing.data]);
  const staff = useStaffList({ active: true, size: 100 }, can("STAFF_VIEW"));
  // Only owners and branch admins take payments at the counter, so they are the choices for "collected by".
  const collectorNames = new Set<string>([me]);
  staff.data?.content
    .filter(
      (m) =>
        m.roles.includes("SUPER_ADMIN") ||
        (m.roles.includes("LOCATION_ADMIN") &&
          m.locationIds.includes(locationId)),
    )
    .forEach((m) => collectorNames.add(m.fullName ?? m.username));
  const collectors = [...collectorNames];
  // "owner" (a username) should resolve to "Owner Boss" when pasted.
  const usernames = new Map<string, string>([
    [user.username.toLowerCase(), me],
  ]);
  staff.data?.content.forEach((m) =>
    usernames.set(m.username.toLowerCase(), m.fullName ?? m.username),
  );

  // Each member is entered on their own: nothing is copied from the row above.
  const fresh = (): GridRow => ({
    key: newKey(),
    data: { ...emptyRow(), collectedBy: me, paymentMode: "Cash" },
  });
  const [rows, setRows] = useState<GridRow[]>(() =>
    Array.from({ length: 3 }, () => fresh()),
  );
  const [results, setResults] = useState<Record<number, ImportRowResult>>({});
  const [skipInvalid, setSkipInvalid] = useState(false);
  const [pasteOpen, setPasteOpen] = useState(false);
  const [banner, setBanner] = useState<{
    imported: number;
    skipped: number;
  } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);

  const dryRun = useImportDryRun(locationId);
  const commit = useImportCommit(locationId);

  const filled = rows.filter((r) => !isBlankRow(r.data));
  const checked = filled.filter((r) => results[r.key]);
  const okRows = filled.filter((r) => results[r.key]?.status === "OK");
  const badRows = filled.filter((r) => results[r.key]?.status === "ERROR");
  const unchecked = filled.length - checked.length;
  const allChecked = filled.length > 0 && unchecked === 0;

  const edit = (key: number, column: Column, value: string) => {
    setBanner(null);
    setRows((rs) => {
      return rs.map((r) =>
        r.key === key ? { ...r, data: { ...r.data, [column]: value } } : r,
      );
    });
    setResults((m) => {
      if (!m[key]) {
        return m;
      }
      const rest = { ...m };
      delete rest[key];
      return rest;
    });
  };

  const addRow = () => setRows((rs) => [...rs, fresh()]);
  const removeRow = (key: number) =>
    setRows((rs) =>
      rs.length > 1
        ? rs.filter((r) => r.key !== key)
        : rs.map((r) => ({ ...r, data: emptyRow() })),
    );

  /** Places pasted rows from {@code startRow}, using blank rows first and adding more as needed. */
  const place = (
    incoming: ImportRowInput[],
    startRow: number,
    startColumn = 0,
  ) => {
    if (incoming.length === 0) {
      return;
    }
    setBanner(null);
    setError(null);
    setRows((rs) => {
      const next = [...rs];
      incoming.forEach((src, i) => {
        const data = { ...emptyRow(), collectedBy: me, paymentMode: "Cash" };
        COLUMNS.forEach((c, ci) => {
          if (ci >= startColumn && src[c] !== "") {
            data[c] = tidy(c, src[c]);
          }
        });
        const at = startRow + i;
        const existing = next[at];
        if (existing) {
          // Keep what is already typed in columns the paste did not carry.
          const merged = { ...existing.data };
          COLUMNS.forEach((c, ci) => {
            if (ci >= startColumn && (src[c] !== "" || startColumn === 0)) {
              merged[c] =
                src[c] === "" && (c === "collectedBy" || c === "paymentMode")
                  ? merged[c]
                  : data[c];
            }
            if (c === "amount") {
              merged[c] = "";
            }
          });
          next[at] = { key: existing.key, data: merged };
        } else if (next.length < MAX_ROWS) {
          next.push({ key: newKey(), data });
        }
      });
      return next.slice(0, MAX_ROWS);
    });
    setResults({});
    if (startRow + incoming.length > MAX_ROWS) {
      setError(
        `Only the first ${MAX_ROWS} rows fit in one import. Import these, then paste the rest.`,
      );
    }
  };

  /** Makes pasted cells fit their columns: ten-digit phones, short names, a plan the branch sells, a real date, a known collector. */
  const tidy = (column: Column, value: string): string => {
    switch (column) {
      case "name":
        return value.replace(/\s+/g, " ").trim().slice(0, NAME_MAX);
      case "phone":
        return cleanPhone(value);
      case "plan":
        return matchPlan(value, plans)?.name ?? value.trim();
      case "startDate":
        return parseDate(value) ?? "";
      case "collectedBy":
        return (
          collectors.find(
            (c) => c.toLowerCase() === value.trim().toLowerCase(),
          ) ??
          usernames.get(value.trim().toLowerCase()) ??
          value.trim()
        );
      case "paymentMode":
        return canonicalMode(value);
      default:
        return "";
    }
  };

  const pasteText = (text: string, startRow: number, startColumn: number) => {
    const table = parseTable(text);
    const asRows = tableToRows(table);
    // A header line sets the column order itself, so it always starts at the first column.
    const hadHeader = table.length > asRows.length;
    place(asRows, startRow, hadHeader ? 0 : startColumn);
  };

  const onPaste = (
    event: ClipboardEvent<HTMLElement>,
    rowIndex: number,
    column: Column,
    key: number,
  ) => {
    const text = event.clipboardData.getData("text");
    if (!/[\t\n\r]/.test(text.trim())) {
      // One value pasted into one cell: still tidy it (a phone with +91 and spaces, for instance).
      if (column === "phone" || column === "name") {
        event.preventDefault();
        edit(key, column, tidy(column, text));
      }
      return;
    }
    event.preventDefault();
    pasteText(text, rowIndex, COLUMNS.indexOf(column));
  };

  const onKeyDown = (
    event: KeyboardEvent<HTMLElement>,
    rowIndex: number,
    column: Column,
  ) => {
    if (event.key !== "Enter" || event.shiftKey) {
      return;
    }
    event.preventDefault();
    const goTo = (index: number) =>
      requestAnimationFrame(() =>
        document
          .querySelector<HTMLElement>(`[data-cell="${index}-${column}"]`)
          ?.focus(),
      );
    if (rowIndex === rows.length - 1) {
      addRow();
    }
    goTo(rowIndex + 1);
  };

  const onFile = async (file: File | undefined) => {
    if (!file) {
      return;
    }
    if (file.size > 2_000_000) {
      setError("That file is too large. Keep it to a few hundred rows.");
      return;
    }
    pasteText(await file.text(), firstBlank(), 0);
    if (fileInput.current) {
      fileInput.current.value = "";
    }
  };

  const firstBlank = () => {
    const i = rows.findIndex((r) => isBlankRow(r.data));
    return i === -1 ? rows.length : i;
  };

  const check = async () => {
    setError(null);
    setBanner(null);
    try {
      const res = await dryRun.mutateAsync(filled.map((r) => r.data));
      const m: Record<number, ImportRowResult> = {};
      res.rows.forEach((r) => {
        const row = filled[r.row - 1];
        if (row) {
          m[row.key] = r;
        }
      });
      setResults(m);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const doImport = async () => {
    setError(null);
    try {
      const payload = skipInvalid ? filled : okRows;
      const res = await commit.mutateAsync({
        rows: payload.map((r) => r.data),
        skipInvalid,
      });
      toast.success(
        `Imported ${res.imported} ${res.imported === 1 ? "member" : "members"}`,
      );
      setBanner({ imported: res.imported, skipped: res.skipped });
      // What went in leaves the grid; whatever was skipped stays so it can be fixed.
      const failed = new Set(
        res.rows
          .filter((r) => r.status === "ERROR")
          .map((r) => payload[r.row - 1]?.key),
      );
      const keep = rows.filter((r) => failed.has(r.key));
      setRows(
        keep.length > 0 ? keep : Array.from({ length: 4 }, () => fresh()),
      );
      const kept: Record<number, ImportRowResult> = {};
      res.rows.forEach((r) => {
        const k = payload[r.row - 1]?.key;
        if (r.status === "ERROR" && k !== undefined) {
          kept[k] = r;
        }
      });
      setResults(kept);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const changeLocation = (id: string) => {
    setPicked(id);
    setResults({});
  };

  return (
    <>
      <PageHeader
        title="Import members"
        description="Enter members who already have a plan: name, phone, plan and start date. The expiry date is worked out for you and the payment is recorded against whoever collected it. Everything else can be filled in later from the member's profile."
      />

      <Card className="mb-6">
        <div className="mb-4 flex flex-wrap items-center gap-3">
          {open.length > 1 ? (
            <FilterSelect
              aria-label="Location"
              value={locationId}
              onChange={(e) => changeLocation(e.target.value)}
            >
              {open.map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name}
                </option>
              ))}
            </FilterSelect>
          ) : (
            location && <Badge>{location.name}</Badge>
          )}
          <Button
            variant="secondary"
            size="sm"
            icon={<LuClipboardPaste className="size-4" />}
            onClick={() => setPasteOpen(true)}
          >
            Paste from Excel
          </Button>
          <Button
            variant="secondary"
            size="sm"
            icon={<LuFileUp className="size-4" />}
            onClick={() => fileInput.current?.click()}
          >
            Upload CSV
          </Button>
          <input
            ref={fileInput}
            type="file"
            accept=".csv,.tsv,.txt,text/csv"
            className="hidden"
            aria-label="CSV file"
            onChange={(e) => void onFile(e.target.files?.[0])}
          />
          <p className="ml-auto text-sm text-muted">
            {filled.length} {filled.length === 1 ? "row" : "rows"}
            {allChecked &&
              ` · ${okRows.length} ready${badRows.length ? ` · ${badRows.length} to fix` : ""}`}
          </p>
        </div>

        {pricing.isSuccess && plans.length === 0 && (
          <p className="mb-4 rounded-xl border border-warning/40 bg-warning/10 px-4 py-3 text-sm text-warning">
            No plan has a price at this location yet. Set prices under{" "}
            <Link href="/plans" className="font-semibold underline">
              Plans &amp; pricing
            </Link>{" "}
            first.
          </p>
        )}
        {pricing.isError && (
          <FormError message={errorMessage(pricing.error)} className="mb-4" />
        )}
        <FormError message={error} className="mb-4" />
        {banner && (
          <p className="mb-4 flex flex-wrap items-center gap-2 rounded-xl border border-success/40 bg-success/10 px-4 py-3 text-sm text-success">
            <LuCircleCheck className="size-4 shrink-0" />
            <span>
              Imported {banner.imported}{" "}
              {banner.imported === 1 ? "member" : "members"}
              {banner.skipped > 0 ? `, ${banner.skipped} left here to fix` : ""}
              .
            </span>
            <Link
              href="/members?stage=MEMBER"
              className="font-semibold underline"
            >
              View members
            </Link>
          </p>
        )}

        <div
          role="table"
          aria-label="Members to import"
          className="space-y-3 lg:space-y-0.5"
        >
          <div
            role="row"
            className={cn(
              "hidden px-0 pb-1 text-xs font-semibold tracking-wider text-muted uppercase",
              GRID,
              "lg:grid",
            )}
          >
            <span role="columnheader">#</span>
            <span role="columnheader" className="px-2">
              Name
            </span>
            <span role="columnheader" className="px-2">
              Phone
            </span>
            <span role="columnheader" className="px-2">
              Plan
            </span>
            <span role="columnheader" className="px-2">
              Start date
            </span>
            <span role="columnheader" className="px-2">
              Collected by
            </span>
            <span role="columnheader" className="px-2">
              Payment
            </span>
            <span />
          </div>
          {rows.map((row, index) => (
            <GridLine
              key={row.key}
              index={index}
              row={row}
              result={results[row.key]}
              plans={plans}
              collectors={collectors}
              onEdit={edit}
              onRemove={removeRow}
              onPaste={onPaste}
              onKeyDown={onKeyDown}
            />
          ))}
        </div>

        <div className="mt-4 flex flex-col gap-3 border-t border-line pt-4">
          <div className="flex flex-wrap items-center gap-3">
            <Button
              variant="secondary"
              size="sm"
              icon={<LuPlus className="size-4" />}
              onClick={addRow}
              disabled={rows.length >= MAX_ROWS}
            >
              Add row
            </Button>
          </div>
          <div className="glass-bar sticky bottom-0 -mx-5 flex flex-wrap items-center gap-3 border-t border-line px-5 py-3 sm:-mx-6 sm:px-6 lg:static lg:mx-0 lg:border-0 lg:bg-transparent lg:p-0 lg:backdrop-blur-none">
            {allChecked && badRows.length > 0 && (
              <Switch
                checked={skipInvalid}
                onChange={setSkipInvalid}
                label="Skip rows with problems"
              />
            )}
            <div className="ml-auto flex w-full gap-3 sm:w-auto">
              <Button
                className="flex-1 sm:flex-none"
                variant="secondary"
                onClick={() => void check()}
                loading={dryRun.isPending}
                disabled={filled.length === 0 || !locationId}
              >
                Check rows
              </Button>
              <Button
                className="flex-1 sm:flex-none"
                onClick={() => void doImport()}
                loading={commit.isPending}
                disabled={
                  !allChecked ||
                  okRows.length === 0 ||
                  (badRows.length > 0 && !skipInvalid)
                }
              >
                {okRows.length > 0 && allChecked
                  ? `Import ${okRows.length}`
                  : "Import"}
              </Button>
            </div>
          </div>
        </div>
        {unchecked > 0 && checked.length > 0 && (
          <p className="mt-3 text-xs text-muted sm:text-right">
            {unchecked} row(s) changed since the last check. Check again to
            import.
          </p>
        )}
      </Card>

      <PasteModal
        open={pasteOpen}
        onClose={() => setPasteOpen(false)}
        onPaste={(text) => pasteText(text, firstBlank(), 0)}
      />
      <History />
    </>
  );
}

function GridLine({
  index,
  row,
  result,
  plans,
  collectors,
  onEdit,
  onRemove,
  onPaste,
  onKeyDown,
}: {
  index: number;
  row: GridRow;
  result?: ImportRowResult;
  plans: OfferedPlan[];
  collectors: string[];
  onEdit: (key: number, column: Column, value: string) => void;
  onRemove: (key: number) => void;
  onPaste: (
    e: ClipboardEvent<HTMLElement>,
    rowIndex: number,
    column: Column,
    key: number,
  ) => void;
  onKeyDown: (
    e: KeyboardEvent<HTMLElement>,
    rowIndex: number,
    column: Column,
  ) => void;
}) {
  const d = row.data;
  const blank = isBlankRow(d);
  const bad = result?.status === "ERROR";
  const today = todayIso();
  const planKnown = d.plan === "" || plans.some((p) => p.name === d.plan);
  const collectorKnown =
    d.collectedBy === "" || collectors.includes(d.collectedBy);
  const modeKnown = MODE_CHOICES.includes(d.paymentMode);
  const n = index + 1;

  const common = (column: Column) => ({
    "data-cell": `${index}-${column}`,
    value: d[column],
    onChange: (e: { target: { value: string } }) =>
      onEdit(row.key, column, e.target.value),
    onPaste: (e: ClipboardEvent<HTMLElement>) =>
      onPaste(e, index, column, row.key),
    onKeyDown: (e: KeyboardEvent<HTMLElement>) => onKeyDown(e, index, column),
  });

  return (
    <div
      role="row"
      className={cn(
        "rounded-2xl border border-line bg-foreground/[0.02] p-4 shadow-sm lg:rounded-xl lg:border-transparent lg:bg-transparent lg:p-0.5 lg:shadow-none",
        bad && "border-danger/40 bg-danger/5 lg:border-transparent",
        result?.status === "OK" &&
          "border-success/40 bg-success/5 lg:border-transparent",
      )}
    >
      <div className={cn("grid grid-cols-2 gap-x-3 gap-y-3", GRID)}>
        <div className="col-span-2 flex items-center justify-between lg:contents">
          <span className="flex items-center gap-2.5 text-sm font-semibold tabular-nums lg:pl-1 lg:text-xs lg:font-normal lg:text-muted">
            <span className="flex size-7 items-center justify-center rounded-full bg-accent/15 text-xs text-accent-ink lg:hidden">
              {n}
            </span>
            <span className="lg:hidden">Member</span>
            <span className="hidden lg:inline">{n}</span>
          </span>
          <button
            type="button"
            aria-label={`Remove row ${n}`}
            onClick={() => onRemove(row.key)}
            className={cn(
              "-m-2 rounded-lg p-3 text-muted transition hover:bg-danger/10 hover:text-danger lg:order-last lg:m-0 lg:p-2",
              blank && "opacity-40",
            )}
          >
            <LuTrash2 className="size-4" />
          </button>
        </div>
        <Cell label="Name" className="col-span-2 lg:col-span-1">
          <input
            className={cell}
            aria-label={`Name, row ${n}`}
            placeholder="Full name"
            autoComplete="off"
            maxLength={NAME_MAX}
            {...common("name")}
          />
        </Cell>
        <Cell label="Phone" className="col-span-2 lg:col-span-1">
          <input
            className={cell}
            aria-label={`Phone, row ${n}`}
            inputMode="numeric"
            autoComplete="off"
            maxLength={10}
            placeholder="10 digits"
            {...common("phone")}
            onChange={(e) =>
              onEdit(
                row.key,
                "phone",
                e.target.value.replace(/\D/g, "").slice(0, 10),
              )
            }
          />
        </Cell>
        <Cell label="Plan">
          <select
            className={cn(
              cell,
              "cursor-pointer",
              !planKnown && "border-danger",
            )}
            aria-label={`Plan, row ${n}`}
            {...common("plan")}
          >
            <option value="">Choose</option>
            {!planKnown && (
              <option value={d.plan}>{d.plan} (not sold here)</option>
            )}
            {plans.map((p) => (
              <option key={p.planId} value={p.name}>
                {p.name}
              </option>
            ))}
          </select>
        </Cell>
        <Cell label="Start date">
          <input
            type="date"
            className={cn(cell, "min-w-0")}
            aria-label={`Start date, row ${n}`}
            min={addDaysIso(today, -365 * 5)}
            max={addDaysIso(today, 31)}
            {...common("startDate")}
          />
        </Cell>
        <Cell label="Collected by">
          <select
            className={cn(
              cell,
              "cursor-pointer",
              !collectorKnown && "border-danger",
            )}
            aria-label={`Collected by, row ${n}`}
            {...common("collectedBy")}
          >
            {!collectorKnown && (
              <option value={d.collectedBy}>
                {d.collectedBy} (not an admin)
              </option>
            )}
            {collectors.map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </Cell>
        <Cell label="Payment">
          <select
            className={cn(
              cell,
              "cursor-pointer",
              !modeKnown && d.paymentMode && "border-danger",
            )}
            aria-label={`Payment mode, row ${n}`}
            {...common("paymentMode")}
          >
            {!modeKnown && (
              <option value={d.paymentMode}>{d.paymentMode || "Choose"}</option>
            )}
            {MODE_CHOICES.map((m) => (
              <option key={m} value={m}>
                {m}
              </option>
            ))}
          </select>
        </Cell>
      </div>
      {result && (
        <div className="mt-2 lg:ml-8 lg:px-1 lg:pb-1">
          {bad ? (
            <p
              role="alert"
              className="flex items-start gap-1.5 text-xs text-danger"
            >
              <LuCircleAlert className="mt-0.5 size-3.5 shrink-0" />
              {result.errors.join(". ")}.
            </p>
          ) : (
            <p className="flex items-start gap-1.5 text-xs text-success">
              <LuCircleCheck className="mt-0.5 size-3.5 shrink-0" />
              <span>
                {result.planName}:{" "}
                {result.startDate && formatDate(result.startDate)} to{" "}
                <strong>{result.endDate && formatDate(result.endDate)}</strong>
                {result.amountPaise !== undefined &&
                  `, ${formatMoney(result.amountPaise)}`}
                {!result.amountGiven && " (plan price, not counted in revenue)"}
                , collected by {result.collectedByName}
              </span>
            </p>
          )}
        </div>
      )}
    </div>
  );
}

/** A grid cell with a visible label on phones; on wide screens the column header carries it. */
function Cell({
  label,
  className,
  children,
}: {
  label: string;
  className?: string;
  children: ReactNode;
}) {
  return (
    <label className={cn("block min-w-0", className)}>
      <span
        aria-hidden
        className="mb-1.5 block text-xs font-semibold text-muted lg:hidden"
      >
        {label}
      </span>
      {children}
    </label>
  );
}

function PasteModal({
  open,
  onClose,
  onPaste,
}: {
  open: boolean;
  onClose: () => void;
  onPaste: (text: string) => void;
}) {
  const [text, setText] = useState("");
  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Paste from Excel"
      description="Copy the rows from your sheet and paste them here. Columns in this order: Name, Phone, Plan, Start date, Collected by, Payment mode, Amount. A header row is fine, in any column order."
      size="lg"
      footer={
        <>
          <Button variant="ghost" onClick={onClose}>
            Cancel
          </Button>
          <Button
            disabled={text.trim() === ""}
            onClick={() => {
              onPaste(text);
              setText("");
              onClose();
            }}
          >
            Add to grid
          </Button>
        </>
      }
    >
      <TextareaField
        label="Rows"
        rows={10}
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder={
          "Asha Sharma\t9876543210\t3 months\t01/12/2026\tRavi Kumar\tUPI"
        }
      />
    </Modal>
  );
}

function History() {
  const { data, isPending, isError, error, refetch } = useImportHistory();
  const rollback = useRollbackImport();
  const toast = useToast();
  const [target, setTarget] = useState<ImportBatch | null>(null);

  const confirm = async () => {
    if (!target) {
      return;
    }
    try {
      await rollback.mutateAsync(target.id);
      toast.success("Import undone");
      setTarget(null);
    } catch (e) {
      setTarget(null);
      toast.error(errorMessage(e));
    }
  };

  return (
    <Card>
      <CardHeader
        title="Earlier imports"
        description="Undo an import to remove the people and payments it created. Not possible once any of them has had later activity, such as a renewal or a note."
      />
      {isPending ? (
        <ListSkeleton rows={2} />
      ) : isError ? (
        <ErrorState
          message={errorMessage(error)}
          onRetry={() => void refetch()}
        />
      ) : data.length === 0 ? (
        <p className="text-sm text-muted">No imports yet.</p>
      ) : (
        <>
          <ul className="-mx-5 divide-y divide-line border-t border-line md:hidden sm:-mx-6">
            {data.map((b) => (
              <li
                key={b.id}
                className="flex items-center justify-between gap-3 px-5 py-4 sm:px-6"
              >
                <span className="min-w-0 text-sm">
                  <span className="block font-semibold">
                    {b.rowsImported}{" "}
                    {b.rowsImported === 1 ? "member" : "members"} ·{" "}
                    {b.locationCode}
                  </span>
                  <span className="block text-muted">
                    {formatDateTime(b.createdAt)}
                    {b.createdBy ? ` · ${b.createdBy}` : ""}
                  </span>
                  <span className="mt-1.5 block">
                    {b.status === "COMMITTED" ? (
                      <Badge tone="success">Imported</Badge>
                    ) : (
                      <Badge>Undone</Badge>
                    )}
                  </span>
                </span>
                {b.status === "COMMITTED" && (
                  <Button
                    variant="secondary"
                    size="sm"
                    icon={<LuUndo2 className="size-4" />}
                    onClick={() => setTarget(b)}
                  >
                    Undo
                  </Button>
                )}
              </li>
            ))}
          </ul>
          <div className="hidden md:block">
            <Table className="min-w-[36rem]">
              <thead>
                <tr>
                  <Th>When</Th>
                  <Th>Location</Th>
                  <Th className="text-right">Imported</Th>
                  <Th>Status</Th>
                  <Th />
                </tr>
              </thead>
              <tbody>
                {data.map((b) => (
                  <Tr key={b.id}>
                    <Td>
                      {formatDateTime(b.createdAt)}
                      {b.createdBy && (
                        <span className="block text-xs text-muted">
                          {b.createdBy}
                        </span>
                      )}
                    </Td>
                    <Td>{b.locationCode}</Td>
                    <Td className="text-right tabular-nums">
                      {b.rowsImported}
                      {b.rowsSkipped > 0 && (
                        <span className="text-muted"> of {b.rowsTotal}</span>
                      )}
                    </Td>
                    <Td>
                      {b.status === "COMMITTED" ? (
                        <Badge tone="success">Imported</Badge>
                      ) : (
                        <Badge>Undone</Badge>
                      )}
                    </Td>
                    <Td className="text-right">
                      {b.status === "COMMITTED" && (
                        <Button
                          variant="ghost"
                          size="sm"
                          icon={<LuUndo2 className="size-4" />}
                          onClick={() => setTarget(b)}
                        >
                          Undo
                        </Button>
                      )}
                    </Td>
                  </Tr>
                ))}
              </tbody>
            </Table>
          </div>
        </>
      )}
      <ConfirmDialog
        open={target !== null}
        onClose={() => setTarget(null)}
        onConfirm={() => void confirm()}
        title="Undo this import?"
        confirmLabel="Undo import"
        loading={rollback.isPending}
      >
        This removes the {target?.rowsImported} imported{" "}
        {target?.rowsImported === 1 ? "member" : "members"} and their payments.
        It is refused if any of them has been renewed, edited or had a note
        since.
      </ConfirmDialog>
    </Card>
  );
}
