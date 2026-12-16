"use client";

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
            <Td>
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-bold">{plan.name}</span>
                {!plan.active && <Badge>Archived</Badge>}
                {onEditPlan && (
                  <button
                    type="button"
                    onClick={() => onEditPlan(plan)}
                    aria-label={`Edit ${plan.name}`}
                    className="rounded-md p-1 text-muted transition hover:text-foreground"
                  >
                    <LuPencil className="size-3.5" />
                  </button>
                )}
              </div>
              <div className="mt-0.5 text-xs text-muted">{durationLabel(plan.durationMonths)}</div>
            </Td>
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

function Cell({ cell, editable, onClick }: { cell?: PlanLocationPricing; editable: boolean; onClick: () => void }) {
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
    <div className="space-y-1.5">
      {editable ? (
        <button
          type="button"
          onClick={onClick}
          className="-mx-2.5 -my-1.5 block rounded-lg px-2.5 py-1.5 text-left transition hover:bg-foreground/[0.06] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent"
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
