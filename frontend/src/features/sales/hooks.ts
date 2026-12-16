import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { importApi, salesApi, type PaymentSearch, type SellInput } from "@/lib/api/sales";
import type { ImportRowInput, PaymentMode } from "@/lib/api/types";
import { peopleKeys } from "@/features/people/hooks";

export const salesKeys = {
  memberships: (personId: string) => ["sales", "memberships", personId] as const,
  quote: (personId: string, planId: string, startDate: string) => ["sales", "quote", personId, planId, startDate] as const,
  payments: (params: PaymentSearch) => ["sales", "payments", params] as const,
  receipt: (id: string) => ["sales", "receipt", id] as const,
  dashboard: (locationId: string, mode: string) => ["sales", "dashboard", locationId, mode] as const,
  imports: ["sales", "imports"] as const,
};

export const useMemberships = (personId: string) =>
  useQuery({ queryKey: salesKeys.memberships(personId), queryFn: () => salesApi.memberships(personId) });

export const useSaleQuote = (personId: string, planId: string, startDate: string) =>
  useQuery({
    queryKey: salesKeys.quote(personId, planId, startDate),
    queryFn: () => salesApi.quote(personId, planId, startDate || undefined),
    enabled: planId !== "",
    retry: false,
  });

export const usePayments = (params: PaymentSearch, enabled = true) =>
  useQuery({ queryKey: salesKeys.payments(params), queryFn: () => salesApi.payments(params), placeholderData: keepPreviousData, enabled });

export const useReceipt = (id: string) => useQuery({ queryKey: salesKeys.receipt(id), queryFn: () => salesApi.receipt(id) });

export const useDashboard = (locationId: string, mode: PaymentMode | "", enabled = true) =>
  useQuery({
    queryKey: salesKeys.dashboard(locationId, mode),
    queryFn: () => salesApi.dashboard(locationId || undefined, mode || undefined),
    enabled,
    placeholderData: keepPreviousData,
  });

/** A sale, void or extension changes the member's status, the money lists and the dashboard, so refresh them all. */
function useRefreshAfterMoneyChange() {
  const qc = useQueryClient();
  return () => Promise.all([qc.invalidateQueries({ queryKey: ["sales"] }), qc.invalidateQueries({ queryKey: peopleKeys.all })]);
}

export function useSell(personId: string) {
  const refresh = useRefreshAfterMoneyChange();
  return useMutation({ mutationFn: (input: SellInput) => salesApi.sell(personId, input), onSuccess: refresh });
}

export function useExtend() {
  const refresh = useRefreshAfterMoneyChange();
  return useMutation({
    mutationFn: ({ id, days, reason }: { id: string; days: number; reason: string }) => salesApi.extend(id, { days, reason }),
    onSuccess: refresh,
  });
}

export function useVoidPayment(id: string) {
  const refresh = useRefreshAfterMoneyChange();
  return useMutation({ mutationFn: (reason: string) => salesApi.voidPayment(id, reason), onSuccess: refresh });
}

export const useImportHistory = () => useQuery({ queryKey: salesKeys.imports, queryFn: () => importApi.history() });

export const useImportDryRun = (locationId: string) =>
  useMutation({ mutationFn: (rows: ImportRowInput[]) => importApi.dryRun(locationId, rows) });

export function useImportCommit(locationId: string) {
  const refresh = useRefreshAfterMoneyChange();
  return useMutation({
    mutationFn: ({ rows, skipInvalid }: { rows: ImportRowInput[]; skipInvalid: boolean }) => importApi.commit(locationId, rows, skipInvalid),
    onSuccess: refresh,
  });
}

export function useRollbackImport() {
  const refresh = useRefreshAfterMoneyChange();
  return useMutation({ mutationFn: (id: string) => importApi.rollback(id), onSuccess: refresh });
}
