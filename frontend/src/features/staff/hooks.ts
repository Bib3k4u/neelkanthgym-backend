import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useToast } from "@/components/ui";
import {
  staffApi,
  type CreateStaffInput,
  type StaffSearch,
  type UpdateSelfProfileInput,
  type UpdateStaffAccessInput,
  type UpdateStaffProfileInput,
  type WebsiteProfileInput,
} from "@/lib/api/staff";
import type { UploadReceipt } from "@/lib/api/media";

export const staffKeys = {
  all: ["staff"] as const,
  list: (params: StaffSearch) => ["staff", "list", params] as const,
  detail: (id: string) => ["staff", "detail", id] as const,
};

export function useStaffList(params: StaffSearch, enabled = true) {
  return useQuery({
    queryKey: staffKeys.list(params),
    queryFn: () => staffApi.search(params),
    placeholderData: keepPreviousData,
    enabled,
  });
}

export function useStaffMember(id: string) {
  return useQuery({ queryKey: staffKeys.detail(id), queryFn: () => staffApi.get(id) });
}

function useInvalidateStaff() {
  const qc = useQueryClient();
  return () => qc.invalidateQueries({ queryKey: staffKeys.all });
}

export function useCreateStaff() {
  const invalidate = useInvalidateStaff();
  return useMutation({ mutationFn: (input: CreateStaffInput) => staffApi.create(input), onSuccess: invalidate });
}

export function useUpdateStaffProfile(id: string) {
  const invalidate = useInvalidateStaff();
  return useMutation({ mutationFn: (input: UpdateStaffProfileInput) => staffApi.updateProfile(id, input), onSuccess: invalidate });
}

export function useUpdateStaffAccess(id: string) {
  const invalidate = useInvalidateStaff();
  return useMutation({ mutationFn: (input: UpdateStaffAccessInput) => staffApi.updateAccess(id, input), onSuccess: invalidate });
}

export function useDeleteStaff() {
  const invalidate = useInvalidateStaff();
  return useMutation({ mutationFn: (id: string) => staffApi.remove(id), onSuccess: invalidate });
}

export function useUpdateMyProfile() {
  const invalidate = useInvalidateStaff();
  return useMutation({ mutationFn: (input: UpdateSelfProfileInput) => staffApi.updateMe(input), onSuccess: invalidate });
}

/** Upload (or replace) a photo: for yourself when `id` is omitted, otherwise for that person. */
export function useSetStaffPhoto(id?: string) {
  const invalidate = useInvalidateStaff();
  return useMutation({
    mutationFn: (receipt: UploadReceipt) => (id ? staffApi.setPhoto(id, receipt) : staffApi.setMyPhoto(receipt)),
    onSuccess: invalidate,
  });
}

export function useRemoveStaffPhoto(id?: string) {
  const invalidate = useInvalidateStaff();
  return useMutation({
    mutationFn: () => (id ? staffApi.removePhoto(id) : staffApi.removeMyPhoto()),
    onSuccess: invalidate,
  });
}

export function useUpdateStaffWebsite(id: string) {
  const invalidate = useInvalidateStaff();
  return useMutation({ mutationFn: (input: WebsiteProfileInput) => staffApi.updateWebsite(id, input), onSuccess: invalidate });
}

/** Saves the order people appear in on the website (first id first). The caller refreshes the list. */
export function useReorderStaffForWebsite() {
  const invalidate = useInvalidateStaff();
  const toast = useToast();
  // The toast is raised here, not at the call site: the refresh remounts the list, and callbacks passed to
  // mutate() are dropped once the component that called it is gone.
  return useMutation({
    mutationFn: (staffIds: string[]) => staffApi.reorderWebsite(staffIds),
    onSuccess: () => {
      toast.success("Website order saved");
      return invalidate();
    },
  });
}
