"use client";

import { ConfirmDialog, useToast } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import { useDeletePerson } from "./hooks";

/** "Delete this person for good?" The server refuses when they have receipted payments and says why. */
export function DeletePersonDialog({
  person,
  onClose,
  onDeleted,
}: {
  person: { id: string; fullName: string } | null;
  onClose: () => void;
  onDeleted?: () => void;
}) {
  const toast = useToast();
  const remove = useDeletePerson();

  const confirm = async () => {
    if (!person) {
      return;
    }
    try {
      await remove.mutateAsync(person.id);
      toast.success(`${person.fullName} was deleted`);
      onClose();
      onDeleted?.();
    } catch (e) {
      onClose();
      toast.error(errorMessage(e));
    }
  };

  return (
    <ConfirmDialog
      open={person !== null}
      onClose={onClose}
      onConfirm={() => void confirm()}
      loading={remove.isPending}
      title={`Delete ${person?.fullName ?? "this person"}?`}
      confirmLabel="Delete"
    >
      Their details, notes, visits and any imported plan are removed for good and the phone number becomes free to use again. This is not possible once they have paid at the
      counter (receipts are kept); mark them inactive instead.
    </ConfirmDialog>
  );
}
