"use client";

import { ConfirmDialog, useToast } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import { useDeleteStaff } from "./hooks";

/** Deleting staff signs them out at once. Their past payments and audit trail stay, and their phone and email become reusable. */
export function DeleteStaffDialog({
  staff,
  onClose,
  onDeleted,
}: {
  staff: { id: string; name: string } | null;
  onClose: () => void;
  onDeleted?: () => void;
}) {
  const toast = useToast();
  const remove = useDeleteStaff();

  const confirm = async () => {
    if (!staff) {
      return;
    }
    try {
      await remove.mutateAsync(staff.id);
      toast.success(`${staff.name} was deleted`);
      onClose();
      onDeleted?.();
    } catch (e) {
      onClose();
      toast.error(errorMessage(e));
    }
  };

  return (
    <ConfirmDialog
      open={staff !== null}
      onClose={onClose}
      onConfirm={() => void confirm()}
      loading={remove.isPending}
      title={`Delete ${staff?.name ?? "this staff member"}?`}
      confirmLabel="Delete"
    >
      They are signed out and lose access straight away. Payments they collected and the audit trail are kept.
    </ConfirmDialog>
  );
}
