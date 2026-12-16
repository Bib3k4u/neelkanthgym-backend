"use client";

import { useState } from "react";
import { Button, FormError, Modal, Switch, TextField, useToast } from "@/components/ui";
import { useUpdateStaffWebsite } from "@/features/staff/hooks";
import { errorMessage } from "@/lib/api/errors";
import type { Staff } from "@/lib/api/types";

/** Show or hide one person in the website's "Our team" section, and set the title they appear under. */
export function WebsiteDetailsModal({ staff, onClose }: { staff: Staff | null; onClose: () => void }) {
  return staff ? <Dialog staff={staff} onClose={onClose} /> : null;
}

function Dialog({ staff, onClose }: { staff: Staff; onClose: () => void }) {
  const toast = useToast();
  const update = useUpdateStaffWebsite(staff.id);
  const [show, setShow] = useState(staff.showOnWebsite);
  const [title, setTitle] = useState(staff.websiteTitle ?? "");
  const [order, setOrder] = useState(String(staff.websiteOrder));
  const [error, setError] = useState<string | null>(null);
  const name = staff.fullName ?? staff.username;

  const save = async () => {
    setError(null);
    try {
      await update.mutateAsync({ showOnWebsite: show, title: title.trim() || undefined, order: Number(order) });
      toast.success(show ? `${name} is shown on the website` : `${name} is hidden from the website`);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <Modal
      open
      onClose={onClose}
      title={`Website details: ${name}`}
      description="The website shows their photo, name, title and bio. Phone and email are never shown."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={update.isPending}>
            Cancel
          </Button>
          <Button onClick={() => void save()} loading={update.isPending} disabled={!/^\d{1,4}$/.test(order)}>
            Save
          </Button>
        </>
      }
    >
      <div className="space-y-5">
        <FormError message={error} />
        <Switch checked={show} onChange={setShow} label="Show in “Our team”" description="Needs a full name. Add a photo and a short bio for the best look." />
        <TextField label="Title" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={80} hint="For example Founder or Zumba instructor" />
        <TextField
          label="Position"
          inputMode="numeric"
          value={order}
          onChange={(e) => setOrder(e.target.value.replace(/\D/g, "").slice(0, 4))}
          hint="Smaller numbers come first"
        />
      </div>
    </Modal>
  );
}
