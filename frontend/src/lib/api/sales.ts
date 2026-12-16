import { api } from "./client";
import type {
  DashboardSummary,
  ImportBatch,
  ImportCommit,
  ImportDryRun,
  ImportRowInput,
  MembershipView,
  PaymentList,
  PaymentMode,
  PaymentType,
  ReceiptDetail,
  SaleQuote,
  SaleResult,
} from "./types";

export interface SellInput {
  planId: string;
  startDate?: string;
  discountPaise?: number;
  discountReason?: string;
  waiveJoiningFee?: boolean;
  joiningFeeWaiverReason?: string;
  paymentMode: PaymentMode;
  paymentReference?: string;
  expectedTotalPaise?: number;
  notes?: string;
}

export interface PaymentSearch {
  locationId?: string;
  personId?: string;
  from?: string;
  to?: string;
  mode?: PaymentMode;
  collectedBy?: string;
  type?: PaymentType;
  q?: string;
  legacy?: boolean;
  page?: number;
  size?: number;
}

export const salesApi = {
  memberships: (personId: string) => api.get<MembershipView[]>(`/api/v1/people/${personId}/memberships`),
  quote: (personId: string, planId: string, startDate?: string) =>
    api.get<SaleQuote>(`/api/v1/people/${personId}/sale-quote`, { planId, startDate }),
  sell: (personId: string, input: SellInput) => api.post<SaleResult>(`/api/v1/people/${personId}/memberships`, input),
  extend: (membershipId: string, input: { days: number; reason: string }) =>
    api.post<MembershipView>(`/api/v1/memberships/${membershipId}/extend`, input),
  payments: (params: PaymentSearch) => api.get<PaymentList>("/api/v1/payments", { ...params }),
  receipt: (id: string) => api.get<ReceiptDetail>(`/api/v1/payments/${id}`),
  voidPayment: (id: string, reason: string) => api.post<ReceiptDetail>(`/api/v1/payments/${id}/void`, { reason }),
  dashboard: (locationId?: string, mode?: PaymentMode) => api.get<DashboardSummary>("/api/v1/dashboard", { locationId, mode }),
};

export const importApi = {
  dryRun: (locationId: string, rows: ImportRowInput[]) => api.post<ImportDryRun>("/api/v1/imports/dry-run", { locationId, rows }),
  commit: (locationId: string, rows: ImportRowInput[], skipInvalid: boolean) =>
    api.post<ImportCommit>("/api/v1/imports", { locationId, rows, skipInvalid }),
  rollback: (id: string) => api.post<ImportBatch>(`/api/v1/imports/${id}/rollback`),
  history: (locationId?: string) => api.get<ImportBatch[]>("/api/v1/imports", { locationId }),
};
