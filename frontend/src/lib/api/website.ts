import { api } from "./client";
import type { UploadedImage } from "./media";

export interface ImageUrls {
  thumb: string;
  medium: string;
  full: string;
}

export interface GalleryImage {
  id: string;
  urls: ImageUrls;
  caption?: string;
  altText?: string;
  /** Absent means shown for every branch. */
  locationId?: string;
  position: number;
  published: boolean;
  width?: number;
  height?: number;
  bytes?: number;
  format?: string;
  editable: boolean;
  createdAt: string;
  version: number;
}

export interface AddGalleryImageInput {
  upload: { publicId: string; version: number; signature: string };
  width?: number;
  height?: number;
  bytes?: number;
  format?: string;
  caption?: string;
  altText?: string;
  locationId?: string;
  published?: boolean;
}

export interface UpdateGalleryImageInput {
  caption?: string;
  altText?: string;
  locationId?: string;
  published: boolean;
}

export const galleryApi = {
  list: (locationId?: string) => api.get<GalleryImage[]>("/api/v1/gallery", { locationId }),
  add: (input: AddGalleryImageInput) => api.post<GalleryImage>("/api/v1/gallery", input),
  update: (id: string, input: UpdateGalleryImageInput) => api.put<GalleryImage>(`/api/v1/gallery/${id}`, input),
  reorder: (ids: string[]) => api.post<GalleryImage[]>("/api/v1/gallery/reorder", { ids }),
  remove: (id: string) => api.delete(`/api/v1/gallery/${id}`),
};

export function toAddInput(
  image: UploadedImage,
  extra: { locationId?: string; caption?: string; altText?: string; published?: boolean },
): AddGalleryImageInput {
  return {
    upload: { publicId: image.publicId, version: image.version, signature: image.signature },
    width: image.width,
    height: image.height,
    bytes: image.bytes,
    format: image.format,
    ...extra,
  };
}

export type NoticeKind = "INFO" | "CLOSURE" | "HOLIDAY" | "OFFER";
export type NoticeStatus = "DRAFT" | "SCHEDULED" | "LIVE" | "ENDED";

export interface Notice {
  id: string;
  title: string;
  body: string;
  kind: NoticeKind;
  startsOn: string;
  endsOn?: string;
  locationId?: string;
  published: boolean;
  status: NoticeStatus;
  publishedAt?: string;
  editable: boolean;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface NoticeInput {
  title: string;
  body: string;
  kind: NoticeKind;
  startsOn: string;
  endsOn?: string;
  locationId?: string;
  published?: boolean;
}

export const noticesApi = {
  list: (params: { locationId?: string; status?: NoticeStatus }) => api.get<Notice[]>("/api/v1/notices", { ...params }),
  create: (input: NoticeInput) => api.post<Notice>("/api/v1/notices", input),
  update: (id: string, input: NoticeInput) => api.put<Notice>(`/api/v1/notices/${id}`, input),
  publish: (id: string) => api.post<Notice>(`/api/v1/notices/${id}/publish`),
  unpublish: (id: string) => api.post<Notice>(`/api/v1/notices/${id}/unpublish`),
  remove: (id: string) => api.delete(`/api/v1/notices/${id}`),
};
