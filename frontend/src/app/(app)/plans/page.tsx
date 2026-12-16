"use client";

import { useState } from "react";
import { LuCopy, LuPlus, LuTag } from "react-icons/lu";
import { Button, Card, CardHeader, EmptyState, ErrorState, ListSkeleton, PageHeader, Switch, ConfirmDialog, useToast } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { CopyPricingModal } from "@/features/plans/CopyPricingModal";
import { FeesCard } from "@/features/plans/FeesCard";
import { FeesModal } from "@/features/plans/FeesModal";
import { usePlans, useSetPlanActive } from "@/features/plans/hooks";
import { PlanFormModal } from "@/features/plans/PlanFormModal";
import { PriceGrid } from "@/features/plans/PriceGrid";
import { PriceModal } from "@/features/plans/PriceModal";
import { errorMessage } from "@/lib/api/errors";
import type { Location, LocationPricing, Plan, PlanLocationPricing } from "@/lib/api/types";

export default function PlansPage() {
  const { can } = useAuth();
  const toast = useToast();
  const canManage = can("PLAN_MANAGE");
  const [showArchived, setShowArchived] = useState(false);
  const plans = usePlans(canManage && showArchived);
  const locations = useLocations();
  const setActive = useSetPlanActive();

  const [planForm, setPlanForm] = useState<Plan | "new" | null>(null);
  const [priceEdit, setPriceEdit] = useState<{ plan: Plan; cell: PlanLocationPricing } | null>(null);
  const [feesEdit, setFeesEdit] = useState<{ location: Location; pricing?: LocationPricing } | null>(null);
  const [copying, setCopying] = useState(false);
  const [archiving, setArchiving] = useState<Plan | null>(null);

  const activeLocations = (locations.data ?? []).filter((l) => l.active);

  const toggleArchive = async (plan: Plan) => {
    try {
      await setActive.mutateAsync({ id: plan.id, active: !plan.active });
      toast.success(plan.active ? `${plan.name} archived` : `${plan.name} restored`);
      setArchiving(null);
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  const loading = plans.isPending || locations.isPending;
  const failed = plans.isError ? plans.error : locations.isError ? locations.error : null;

  return (
    <>
      <PageHeader
        title="Plans & pricing"
        description={canManage ? "Same plans everywhere, priced per location. All prices include GST." : "What each location sells, and for how much. Prices include GST."}
        actions={
          canManage && (
            <>
              {activeLocations.length > 1 && (
                <Button variant="secondary" icon={<LuCopy className="size-4" />} onClick={() => setCopying(true)}>
                  Copy prices
                </Button>
              )}
              <Button icon={<LuPlus className="size-4" />} onClick={() => setPlanForm("new")}>
                Add plan
              </Button>
            </>
          )
        }
      />

      <div className="space-y-6">
        <Card>
          <CardHeader
            title="Membership plans"
            description={canManage ? "Select a price to change it, switch a plan off at a branch, or schedule a new price." : undefined}
            actions={canManage && <ArchivedToggle checked={showArchived} onChange={setShowArchived} />}
          />
          {loading ? (
            <ListSkeleton rows={4} />
          ) : failed ? (
            <ErrorState message={errorMessage(failed)} onRetry={() => { void plans.refetch(); void locations.refetch(); }} />
          ) : !plans.data || plans.data.length === 0 ? (
            <EmptyState icon={<LuTag />} title="No plans yet" description="Add a plan such as Monthly or Quarterly, then price it per location." />
          ) : (
            <PriceGrid
              plans={plans.data}
              locations={activeLocations}
              onEdit={canManage ? (plan, cell) => setPriceEdit({ plan, cell }) : undefined}
              onEditPlan={canManage ? setPlanForm : undefined}
            />
          )}
        </Card>

        <section aria-labelledby="fees-heading">
          <h2 id="fees-heading" className="mb-1 text-base font-bold tracking-tight">
            Joining fee &amp; day pass
          </h2>
          <p className="mb-5 text-sm text-muted">One-off charges at each location.</p>
          <div className="grid gap-6 md:grid-cols-2">
            {activeLocations.map((l) => (
              <FeesCard key={l.id} location={l} onEdit={canManage ? (location, pricing) => setFeesEdit({ location, pricing }) : undefined} />
            ))}
          </div>
        </section>
      </div>

      <PlanFormModal
        open={planForm !== null}
        plan={planForm === "new" ? undefined : (planForm ?? undefined)}
        onClose={() => setPlanForm(null)}
        onToggleArchive={(plan) => {
          setPlanForm(null);
          if (plan.active) {
            setArchiving(plan);
          } else {
            void toggleArchive(plan);
          }
        }}
      />
      <PriceModal plan={priceEdit?.plan ?? null} cell={priceEdit?.cell ?? null} onClose={() => setPriceEdit(null)} />
      <FeesModal location={feesEdit?.location ?? null} pricing={feesEdit?.pricing} onClose={() => setFeesEdit(null)} />
      <CopyPricingModal open={copying} locations={activeLocations} onClose={() => setCopying(false)} />
      <ConfirmDialog
        open={archiving !== null}
        onClose={() => setArchiving(null)}
        onConfirm={() => archiving && void toggleArchive(archiving)}
        loading={setActive.isPending}
        title={`Archive ${archiving?.name ?? "plan"}?`}
        confirmLabel="Archive"
      >
        It stops being sold at every location. Existing memberships and price history are kept, and you can restore it any time.
      </ConfirmDialog>
    </>
  );
}

function ArchivedToggle({ checked, onChange }: { checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <div className="w-56">
      <Switch checked={checked} onChange={onChange} label="Show archived" />
    </div>
  );
}
