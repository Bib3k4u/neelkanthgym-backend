"use client";

import { LuPencil } from "react-icons/lu";
import { Button, Card, ErrorState, Skeleton } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import type { Location, LocationPricing } from "@/lib/api/types";
import { formatMoney } from "@/lib/format";
import { useLocationPricing } from "./hooks";

/** Joining fee and day pass for one location. */
export function FeesCard({ location, onEdit }: { location: Location; onEdit?: (location: Location, pricing?: LocationPricing) => void }) {
  const { data, isPending, isError, error, refetch } = useLocationPricing(location.id);

  return (
    <Card>
      <div className="mb-4 flex items-start justify-between gap-3">
        <h3 className="text-base font-bold tracking-tight">{location.name}</h3>
        {onEdit && (
          <Button variant="secondary" size="sm" icon={<LuPencil className="size-3.5" />} onClick={() => onEdit(location, data)}>
            Edit
          </Button>
        )}
      </div>
      {isPending ? (
        <Skeleton className="h-12" />
      ) : isError ? (
        <ErrorState message={errorMessage(error)} onRetry={() => void refetch()} />
      ) : (
        <dl className="grid grid-cols-2 gap-5">
          <Stat label="Joining fee" value={formatMoney(data.joiningFeePaise)} />
          <Stat label="Day pass" value={formatMoney(data.dayPassFeePaise)} />
        </dl>
      )}
    </Card>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-xs font-semibold tracking-wider text-muted uppercase">{label}</dt>
      <dd className="mt-1.5 text-2xl font-bold tracking-tight">{value}</dd>
    </div>
  );
}
