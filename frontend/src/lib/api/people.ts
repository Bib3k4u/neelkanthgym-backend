import { api } from "./client";
import type {
  FollowUpStatus,
  Gender,
  LeadSource,
  MembershipStanding,
  Page,
  PaymentMode,
  PersonDetail,
  PersonStage,
  PersonSummary,
  PhoneLookup,
  TrainerOption,
  TrialType,
} from "./types";

export type PeopleSort = "RECENT" | "NAME" | "FOLLOW_UP" | "EXPIRY" | "EXPIRY_DESC";

export interface PeopleSearch {
  q?: string;
  locationId?: string;
  stage?: PersonStage;
  trainerId?: string;
  source?: LeadSource;
  followUpDue?: boolean;
  standing?: MembershipStanding;
  expiryFrom?: string;
  expiryTo?: string;
  planId?: string;
  sort?: PeopleSort;
  page?: number;
  size?: number;
}

/** Details shared by the add and edit forms. */
export interface PersonFields {
  fullName: string;
  phone: string;
  email?: string;
  gender?: Gender;
  dateOfBirth?: string;
  address?: string;
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  photoUrl?: string;
  source?: LeadSource;
  partnerName?: string;
  assignedTrainerId?: string;
  whatsappConsent: boolean;
  notes?: string;
}

export interface CreatePersonInput extends PersonFields {
  locationId: string;
  stage: "LEAD" | "MEMBER";
  followUpDate?: string;
}

export interface TrialInput {
  visitDate: string;
  type: TrialType;
  feePaise?: number;
  paymentMode?: PaymentMode;
  notes?: string;
}

export const peopleApi = {
  search: (params: PeopleSearch) => api.get<Page<PersonSummary>>("/api/v1/people", { ...params }),
  get: (id: string) => api.get<PersonDetail>(`/api/v1/people/${id}`),
  byPhone: (phone: string) => api.get<PhoneLookup>("/api/v1/people/by-phone", { phone }),
  trainerOptions: (locationId: string) => api.get<TrainerOption[]>("/api/v1/people/trainer-options", { locationId }),
  create: (input: CreatePersonInput) => api.post<PersonDetail>("/api/v1/people", input),
  update: (id: string, input: PersonFields) => api.put<PersonDetail>(`/api/v1/people/${id}`, input),
  setFollowUp: (id: string, input: { status: FollowUpStatus; date?: string }) =>
    api.put<PersonDetail>(`/api/v1/people/${id}/follow-up`, input),
  recordTrial: (id: string, input: TrialInput) => api.post<PersonDetail>(`/api/v1/people/${id}/trials`, input),
  changeStage: (id: string, stage: PersonStage) => api.post<PersonDetail>(`/api/v1/people/${id}/stage`, { stage }),
  transfer: (id: string, input: { toLocationId: string; reason?: string }) =>
    api.post<PersonDetail>(`/api/v1/people/${id}/transfer`, input),
  remove: (id: string) => api.delete<void>(`/api/v1/people/${id}`),
  addNote: (id: string, body: string) => api.post<PersonDetail>(`/api/v1/people/${id}/notes`, { body }),
};
