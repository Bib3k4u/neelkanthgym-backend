import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  galleryApi,
  noticesApi,
  type AddGalleryImageInput,
  type NoticeInput,
  type NoticeStatus,
  type UpdateGalleryImageInput,
} from "@/lib/api/website";

export const websiteKeys = {
  gallery: ["gallery"] as const,
  notices: ["notices"] as const,
};

export function useGallery(locationId?: string) {
  return useQuery({
    queryKey: [...websiteKeys.gallery, locationId ?? "all"],
    queryFn: () => galleryApi.list(locationId),
    placeholderData: keepPreviousData,
  });
}

function useRefreshGallery() {
  const qc = useQueryClient();
  return () => qc.invalidateQueries({ queryKey: websiteKeys.gallery });
}

export function useAddGalleryImage() {
  const refresh = useRefreshGallery();
  return useMutation({ mutationFn: (input: AddGalleryImageInput) => galleryApi.add(input), onSuccess: refresh });
}

export function useUpdateGalleryImage(id: string) {
  const refresh = useRefreshGallery();
  return useMutation({ mutationFn: (input: UpdateGalleryImageInput) => galleryApi.update(id, input), onSuccess: refresh });
}

export function useReorderGallery() {
  const refresh = useRefreshGallery();
  return useMutation({ mutationFn: (ids: string[]) => galleryApi.reorder(ids), onSuccess: refresh });
}

export function useDeleteGalleryImage() {
  const refresh = useRefreshGallery();
  return useMutation({ mutationFn: (id: string) => galleryApi.remove(id), onSuccess: refresh });
}

export function useNotices(params: { locationId?: string; status?: NoticeStatus }) {
  return useQuery({
    queryKey: [...websiteKeys.notices, params],
    queryFn: () => noticesApi.list(params),
    placeholderData: keepPreviousData,
  });
}

function useRefreshNotices() {
  const qc = useQueryClient();
  return () => qc.invalidateQueries({ queryKey: websiteKeys.notices });
}

export function useCreateNotice() {
  const refresh = useRefreshNotices();
  return useMutation({ mutationFn: (input: NoticeInput) => noticesApi.create(input), onSuccess: refresh });
}

export function useUpdateNotice(id: string) {
  const refresh = useRefreshNotices();
  return useMutation({ mutationFn: (input: NoticeInput) => noticesApi.update(id, input), onSuccess: refresh });
}

export function usePublishNotice() {
  const refresh = useRefreshNotices();
  return useMutation({
    mutationFn: ({ id, publish }: { id: string; publish: boolean }) => (publish ? noticesApi.publish(id) : noticesApi.unpublish(id)),
    onSuccess: refresh,
  });
}

export function useDeleteNotice() {
  const refresh = useRefreshNotices();
  return useMutation({ mutationFn: (id: string) => noticesApi.remove(id), onSuccess: refresh });
}
