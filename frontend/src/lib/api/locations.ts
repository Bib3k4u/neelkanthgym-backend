import { api } from "./client";
import type { Location } from "./types";

export interface LocationInput {
  name: string;
  addressLine: string;
  country?: string;
  city?: string;
  state?: string;
  pincode?: string;
  phone?: string;
  whatsappNumber?: string;
  email?: string;
  mapLink?: string;
  mapEmbedUrl?: string;
}

export interface CreateLocationInput extends LocationInput {
  code: string;
}

export const locationsApi = {
  list: () => api.get<Location[]>("/api/v1/locations"),
  create: (input: CreateLocationInput) => api.post<Location>("/api/v1/locations", input),
  update: (id: string, input: LocationInput) => api.put<Location>(`/api/v1/locations/${id}`, input),
  remove: (id: string) => api.delete(`/api/v1/locations/${id}`),
  setActive: (id: string, active: boolean) =>
    api.post<Location>(`/api/v1/locations/${id}/${active ? "activate" : "deactivate"}`),
};
