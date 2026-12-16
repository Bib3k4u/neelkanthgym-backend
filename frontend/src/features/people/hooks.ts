import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { peopleApi, type CreatePersonInput, type PeopleSearch, type PersonFields, type TrialInput } from "@/lib/api/people";
import type { FollowUpStatus, PersonDetail, PersonStage } from "@/lib/api/types";

export const peopleKeys = {
  all: ["people"] as const,
  list: (params: PeopleSearch) => ["people", "list", params] as const,
  detail: (id: string) => ["people", "detail", id] as const,
  phone: (phone: string) => ["people", "phone", phone] as const,
  trainers: (locationId: string) => ["people", "trainers", locationId] as const,
};

export function usePeople(params: PeopleSearch) {
  return useQuery({
    queryKey: peopleKeys.list(params),
    queryFn: () => peopleApi.search(params),
    placeholderData: keepPreviousData,
  });
}

export function usePerson(id: string) {
  return useQuery({ queryKey: peopleKeys.detail(id), queryFn: () => peopleApi.get(id) });
}

/** Does this phone number already belong to someone? Only asks once the number is complete. */
export function usePhoneLookup(phone: string, enabled: boolean) {
  return useQuery({
    queryKey: peopleKeys.phone(phone),
    queryFn: () => peopleApi.byPhone(phone),
    enabled: enabled && phone !== "",
    staleTime: 0,
  });
}

export function useTrainerOptions(locationId: string) {
  return useQuery({
    queryKey: peopleKeys.trainers(locationId),
    queryFn: () => peopleApi.trainerOptions(locationId),
    enabled: locationId !== "",
  });
}

/** Writes that return the updated person put it straight into the cache, then refresh the lists. */
function useSavePerson<V>(id: string | null, run: (variables: V) => Promise<PersonDetail>) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: run,
    onSuccess: (person) => {
      qc.setQueryData(peopleKeys.detail(person.id), person);
      void qc.invalidateQueries({ queryKey: ["people", "list"] });
      void qc.invalidateQueries({ queryKey: ["people", "phone"] });
      if (id === null) {
        void qc.invalidateQueries({ queryKey: ["people", "trainers"] });
      }
    },
  });
}

export const useCreatePerson = () => useSavePerson(null, (input: CreatePersonInput) => peopleApi.create(input));
export const useUpdatePerson = (id: string) => useSavePerson(id, (input: PersonFields) => peopleApi.update(id, input));
export const useSetFollowUp = (id: string) =>
  useSavePerson(id, (input: { status: FollowUpStatus; date?: string }) => peopleApi.setFollowUp(id, input));
export const useRecordTrial = (id: string) => useSavePerson(id, (input: TrialInput) => peopleApi.recordTrial(id, input));
export const useChangeStage = (id: string) => useSavePerson(id, (stage: PersonStage) => peopleApi.changeStage(id, stage));
export const useTransferPerson = (id: string) =>
  useSavePerson(id, (input: { toLocationId: string; reason?: string }) => peopleApi.transfer(id, input));
export const useAddNote = (id: string) => useSavePerson(id, (body: string) => peopleApi.addNote(id, body));

export function useDeletePerson() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => peopleApi.remove(id),
    onSuccess: () => Promise.all([qc.invalidateQueries({ queryKey: peopleKeys.all }), qc.invalidateQueries({ queryKey: ["sales"] })]),
  });
}
