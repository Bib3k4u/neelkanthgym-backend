import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  plansApi,
  type CreatePlanInput,
  type SetFeesInput,
  type SetPlanLocationInput,
  type UpdatePlanInput,
} from "@/lib/api/plans";

export const planKeys = {
  all: ["plans"] as const,
  list: (includeInactive: boolean) => ["plans", "list", includeInactive] as const,
  history: (planId: string, locationId: string) => ["plans", "history", planId, locationId] as const,
  fees: (locationId: string) => ["pricing", locationId] as const,
};

export function usePlans(includeInactive = false) {
  return useQuery({ queryKey: planKeys.list(includeInactive), queryFn: () => plansApi.list(includeInactive) });
}

export function usePriceHistory(planId: string, locationId: string, enabled: boolean) {
  return useQuery({
    queryKey: planKeys.history(planId, locationId),
    queryFn: () => plansApi.history(planId, locationId),
    enabled,
  });
}

export function useLocationPricing(locationId: string, enabled = true) {
  return useQuery({ queryKey: planKeys.fees(locationId), queryFn: () => plansApi.pricingFor(locationId), enabled });
}

/** Any pricing change can alter the grid, the history and the fee cards, so refresh all of them. */
function useInvalidatePricing() {
  const qc = useQueryClient();
  return () =>
    Promise.all([
      qc.invalidateQueries({ queryKey: planKeys.all }),
      qc.invalidateQueries({ queryKey: ["pricing"] }),
    ]);
}

export function useCreatePlan() {
  const invalidate = useInvalidatePricing();
  return useMutation({ mutationFn: (input: CreatePlanInput) => plansApi.create(input), onSuccess: invalidate });
}

export function useUpdatePlan(id: string) {
  const invalidate = useInvalidatePricing();
  return useMutation({ mutationFn: (input: UpdatePlanInput) => plansApi.update(id, input), onSuccess: invalidate });
}

export function useSetPlanActive() {
  const invalidate = useInvalidatePricing();
  return useMutation({
    mutationFn: ({ id, active }: { id: string; active: boolean }) => plansApi.setActive(id, active),
    onSuccess: invalidate,
  });
}

export function useSetPlanLocation(planId: string, locationId: string) {
  const invalidate = useInvalidatePricing();
  return useMutation({
    mutationFn: (input: SetPlanLocationInput) => plansApi.setForLocation(planId, locationId, input),
    onSuccess: invalidate,
  });
}

export function useSetFees(locationId: string) {
  const invalidate = useInvalidatePricing();
  return useMutation({ mutationFn: (input: SetFeesInput) => plansApi.setFees(locationId, input), onSuccess: invalidate });
}

export function useCopyPricing() {
  const invalidate = useInvalidatePricing();
  return useMutation({
    mutationFn: (v: { from: string; to: string; overwrite: boolean }) => plansApi.copy(v.from, v.to, v.overwrite),
    onSuccess: invalidate,
  });
}
