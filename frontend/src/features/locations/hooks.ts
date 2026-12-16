import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { locationsApi, type CreateLocationInput, type LocationInput } from "@/lib/api/locations";

export const locationKeys = { all: ["locations"] as const };

export function useLocations() {
  return useQuery({ queryKey: locationKeys.all, queryFn: locationsApi.list });
}

/** Locations feed the staff access screens and the price grid, so refresh those too. */
function useInvalidateAfterLocationChange() {
  const qc = useQueryClient();
  return () => Promise.all([qc.invalidateQueries({ queryKey: locationKeys.all }), qc.invalidateQueries({ queryKey: ["plans"] })]);
}

export function useCreateLocation() {
  const invalidate = useInvalidateAfterLocationChange();
  return useMutation({ mutationFn: (input: CreateLocationInput) => locationsApi.create(input), onSuccess: invalidate });
}

export function useUpdateLocation(id: string) {
  const invalidate = useInvalidateAfterLocationChange();
  return useMutation({ mutationFn: (input: LocationInput) => locationsApi.update(id, input), onSuccess: invalidate });
}

export function useDeleteLocation() {
  const qc = useQueryClient();
  const invalidate = useInvalidateAfterLocationChange();
  return useMutation({
    mutationFn: (id: string) => locationsApi.remove(id),
    // Staff screens show location names and assignments, so they refresh too.
    onSuccess: () => Promise.all([invalidate(), qc.invalidateQueries({ queryKey: ["staff"] }), qc.invalidateQueries({ queryKey: ["pricing"] })]),
  });
}

export function useSetLocationActive() {
  const invalidate = useInvalidateAfterLocationChange();
  return useMutation({
    mutationFn: ({ id, active }: { id: string; active: boolean }) => locationsApi.setActive(id, active),
    onSuccess: invalidate,
  });
}
