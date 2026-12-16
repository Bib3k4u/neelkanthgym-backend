import { api } from "./client";
import type {
  CopyPricingResult,
  LocationPricing,
  Plan,
  PlanLocationPricing,
  PriceHistoryItem,
} from "./types";

export interface CreatePlanInput {
  name: string;
  durationMonths: number;
  description?: string;
  displayOrder?: number;
}

export interface UpdatePlanInput {
  name: string;
  description?: string;
  displayOrder?: number;
}

export interface SetPlanLocationInput {
  available?: boolean;
  amountPaise?: number;
  effectiveFrom?: string;
}

export interface SetFeesInput {
  joiningFeePaise?: number;
  dayPassFeePaise?: number;
  effectiveFrom?: string;
}

export const plansApi = {
  list: (includeInactive = false) => api.get<Plan[]>("/api/v1/plans", { includeInactive }),
  create: (input: CreatePlanInput) => api.post<Plan>("/api/v1/plans", input),
  update: (id: string, input: UpdatePlanInput) => api.put<Plan>(`/api/v1/plans/${id}`, input),
  setActive: (id: string, active: boolean) => api.post<Plan>(`/api/v1/plans/${id}/${active ? "activate" : "archive"}`),
  setForLocation: (planId: string, locationId: string, input: SetPlanLocationInput) =>
    api.put<PlanLocationPricing>(`/api/v1/plans/${planId}/locations/${locationId}`, input),
  history: (planId: string, locationId: string) =>
    api.get<PriceHistoryItem[]>(`/api/v1/plans/${planId}/locations/${locationId}/history`),
  pricingFor: (locationId: string) => api.get<LocationPricing>(`/api/v1/locations/${locationId}/pricing`),
  setFees: (locationId: string, input: SetFeesInput) =>
    api.put<LocationPricing>(`/api/v1/locations/${locationId}/fees`, input),
  copy: (fromLocationId: string, toLocationId: string, overwrite: boolean) =>
    api.post<CopyPricingResult>("/api/v1/pricing/copy", { fromLocationId, toLocationId, overwrite }),
};
