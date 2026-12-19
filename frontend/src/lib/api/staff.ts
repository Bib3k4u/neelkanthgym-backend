import { api } from "./client";
import type { UploadReceipt } from "./media";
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
  /** Left out, it is generated from the full name. */
  username?: string;
  phone?: string;
  email?: string;
  fullName?: string;
  roles: Role[];
  locationIds: string[];
  loginEnabled: boolean;
}

export interface UpdateStaffProfileInput {
  username: string;
  phone?: string;
  email?: string;
  fullName?: string;
  bio?: string;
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
}

export interface WebsiteProfileInput {
  fullName?: string;
  /** Only a Super admin can send this; naming a new owner replaces the old one. */
  owner?: boolean;
  showOnWebsite: boolean;
  title?: string;
  order?: number;
}

export const staffApi = {
  search: (params: StaffSearch) => api.get<Page<Staff>>("/api/v1/staff", { ...params }),
  get: (id: string) => api.get<Staff>(`/api/v1/staff/${id}`),
  create: (input: CreateStaffInput) => api.post<Staff>("/api/v1/staff", input),
  updateProfile: (id: string, input: UpdateStaffProfileInput) => api.put<Staff>(`/api/v1/staff/${id}/profile`, input),
  updateAccess: (id: string, input: UpdateStaffAccessInput) => api.put<Staff>(`/api/v1/staff/${id}/access`, input),
  remove: (id: string) => api.delete(`/api/v1/staff/${id}`),
  me: () => api.get<Staff>("/api/v1/me"),
  setPhoto: (id: string, receipt: UploadReceipt) => api.put<Staff>(`/api/v1/staff/${id}/photo`, receipt),
  removePhoto: (id: string) => api.delete<Staff>(`/api/v1/staff/${id}/photo`),
  setMyPhoto: (receipt: UploadReceipt) => api.put<Staff>("/api/v1/me/photo", receipt),
  removeMyPhoto: () => api.delete<Staff>("/api/v1/me/photo"),
  updateWebsite: (id: string, input: WebsiteProfileInput) => api.put<Staff>(`/api/v1/staff/${id}/website`, input),
  reorderWebsite: (staffIds: string[]) => api.put<void>("/api/v1/staff/website-order", { staffIds }),
  updateMe: (input: UpdateSelfProfileInput) => api.put<Staff>("/api/v1/me/profile", input),
};
