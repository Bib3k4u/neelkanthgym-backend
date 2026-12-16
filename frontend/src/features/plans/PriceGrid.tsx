"use client";

import type { ReactNode } from "react";
import { LuPencil } from "react-icons/lu";
import { Badge, Table, Td, Th, Tr } from "@/components/ui";
import { cn } from "@/lib/cn";
import type { Location, Plan, PlanLocationPricing } from "@/lib/api/types";
import { durationLabel, formatDate, formatMoney } from "@/lib/format";

/** Plans down the side, locations across the top. Each cell is one price at one branch. */
export function PriceGrid({
  plans,
  locations,
  onEdit,
  onEditPlan,
}: {
  plans: Plan[];
  locations: Location[];
  /** Present only for people who may change prices; makes cells clickable. */
  onEdit?: (plan: Plan, cell: PlanLocationPricing) => void;
  onEditPlan?: (plan: Plan) => void;
}) {
  const planTitle = (plan: Plan) => (
    <>
      <div className="flex flex-wrap items-center gap-2">
        <span className="font-bold">{plan.name}</span>
        {!plan.active && <Badge>Archived</Badge>}
        {onEditPlan && (
          <button
            type="button"
            onClick={() => onEditPlan(plan)}
            aria-label={`Edit ${plan.name}`}
            className="grid size-9 place-items-center rounded-md text-muted transition hover:text-foreground md:size-auto md:p-1"
          >
            <LuPencil className="size-4 md:size-3.5" />
          </button>
        )}
      </div>
      <div className="mt-0.5 text-xs text-muted">{durationLabel(plan.durationMonths)}</div>
    </>
  );

  return (
    <>
      {/* Phones: one card per plan, a price line per branch, so nothing scrolls sideways. */}
      <ul className="space-y-3 md:hidden">
        {plans.map((plan) => (
          <li key={plan.id} className={cn("rounded-2xl border border-line bg-glass p-4", !plan.active && "opacity-60")}>
            {planTitle(plan)}
            <dl className="mt-3 divide-y divide-line border-t border-line">
              {locations.map((location) => {
                const cell = plan.locations.find((c) => c.locationId === location.id);
                return (
                  <div key={location.id} className="flex items-start justify-between gap-4 py-3">
                    <dt className="min-w-0 pt-0.5 text-sm font-semibold">{location.name}</dt>
                    <dd className="min-w-0 text-right">
                      <Cell align="right" cell={cell} editable={!!onEdit && plan.active && !!cell} onClick={() => cell && onEdit?.(plan, cell)} />
                    </dd>
                  </div>
                );
              })}
            </dl>
          </li>
        ))}
      </ul>
      <div className="hidden md:block">
        <PlansTable plans={plans} locations={locations} onEdit={onEdit} planTitle={planTitle} />
      </div>
    </>
  );
}

function PlansTable({
  plans,
  locations,
  onEdit,
  planTitle,
}: {
  plans: Plan[];
  locations: Location[];
  onEdit?: (plan: Plan, cell: PlanLocationPricing) => void;
  planTitle: (plan: Plan) => ReactNode;
}) {
  return (
    <Table className="min-w-[44rem]">
      <thead>
        <tr>
          <Th>Plan</Th>
          {locations.map((l) => (
            <Th key={l.id}>{l.name}</Th>
          ))}
        </tr>
      </thead>
      <tbody>
        {plans.map((plan) => (
          <Tr key={plan.id} className={cn(!plan.active && "opacity-60")}>
            <Td>{planTitle(plan)}</Td>
            {locations.map((location) => {
              const cell = plan.locations.find((c) => c.locationId === location.id);
              return (
                <Td key={location.id}>
                  <Cell cell={cell} editable={!!onEdit && plan.active && !!cell} onClick={() => cell && onEdit?.(plan, cell)} />
                </Td>
              );
            })}
          </Tr>
        ))}
      </tbody>
    </Table>
  );
}

function Cell({ cell, editable, onClick, align }: { cell?: PlanLocationPricing; editable: boolean; onClick: () => void; align?: "right" }) {
  const body = !cell || !cell.available ? (
    <>
      <span className="block text-sm text-muted">Not offered</span>
      {cell?.current && <span className="block text-xs text-muted">{formatMoney(cell.current.amountPaise)} saved</span>}
    </>
  ) : cell.current ? (
    <>
      <span className="block text-base font-bold">{formatMoney(cell.current.amountPaise)}</span>
      <span className="block text-xs text-muted">since {formatDate(cell.current.effectiveFrom)}</span>
    </>
  ) : (
    <Badge tone="warning">No price yet</Badge>
  );

  return (
    <div className={cn("space-y-1.5", align === "right" && "flex flex-col items-end")}>
      {editable ? (
        <button
          type="button"
          onClick={onClick}
          className={cn("-mx-2.5 -my-1.5 block rounded-lg px-2.5 py-1.5 transition hover:bg-foreground/[0.06] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent", align === "right" ? "text-right" : "text-left")}
        >
          {body}
        </button>
      ) : (
        <div>{body}</div>
      )}
      {cell?.upcoming && (
        <Badge tone="info">
          {formatMoney(cell.upcoming.amountPaise)} from {formatDate(cell.upcoming.effectiveFrom)}
        </Badge>
      )}
    </div>
  );
}
