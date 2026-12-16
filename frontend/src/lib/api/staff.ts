import { api } from "./client";
import type { Page, Permission, Role, Staff } from "./types";

export interface StaffSearch {
  q?: string;
  role?: Role;
  locationId?: string;
  active?: boolean;
  page?: number;
  size?: number;
}

export interface CreateStaffInput {
  username: string;
  phone: string;
  email?: string;
  fullName?: string;
  roles: Role[];
  locationIds: string[];
  loginEnabled: boolean;
}

export interface UpdateStaffProfileInput {
  username: string;
  phone: string;
  email?: string;
  fullName?: string;
  bio?: string;
  photoUrl?: string;
  photoPublicId?: string;
}

export interface UpdateStaffAccessInput {
  roles: Role[];
  locationIds: string[];
  loginEnabled: boolean;
  active: boolean;
  permissionOverrides: Partial<Record<Permission, boolean>>;
}

export interface UpdateSelfProfileInput {
  fullName?: string;
  bio?: string;
  photoUrl?: string;
  photoPublicId?: string;
}

export const staffApi = {
  search: (params: StaffSearch) => api.get<Page<Staff>>("/api/v1/staff", { ...params }),
  get: (id: string) => api.get<Staff>(`/api/v1/staff/${id}`),
  create: (input: CreateStaffInput) => api.post<Staff>("/api/v1/staff", input),
  updateProfile: (id: string, input: UpdateStaffProfileInput) => api.put<Staff>(`/api/v1/staff/${id}/profile`, input),
  updateAccess: (id: string, input: UpdateStaffAccessInput) => api.put<Staff>(`/api/v1/staff/${id}/access`, input),
  remove: (id: string) => api.delete(`/api/v1/staff/${id}`),
  me: () => api.get<Staff>("/api/v1/me"),
  updateMe: (input: UpdateSelfProfileInput) => api.put<Staff>("/api/v1/me/profile", input),
};
