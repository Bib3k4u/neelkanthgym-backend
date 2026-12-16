"use client";

import { useState } from "react";
import { Button, FormError, Modal, Switch, TextField, useToast } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useUpdateStaffWebsite } from "@/features/staff/hooks";
import { errorMessage } from "@/lib/api/errors";
import type { Staff } from "@/lib/api/types";

/** Show or hide one person in the website's "Our team" section, and set the title they appear under. */
export function WebsiteDetailsModal({ staff, onClose }: { staff: Staff | null; onClose: () => void }) {
  return staff ? <Dialog staff={staff} onClose={onClose} /> : null;
}

function Dialog({ staff, onClose }: { staff: Staff; onClose: () => void }) {
  const toast = useToast();
  const { user } = useAuth();
  const canNameOwner = user?.roles.includes("SUPER_ADMIN") ?? false;
  const [owner, setOwner] = useState(staff.owner);
  const update = useUpdateStaffWebsite(staff.id);
  const [fullName, setFullName] = useState(staff.fullName ?? "");
  const [show, setShow] = useState(staff.showOnWebsite);
  const [title, setTitle] = useState(staff.websiteTitle ?? "");
  const [order, setOrder] = useState(String(staff.websiteOrder));
  const [error, setError] = useState<string | null>(null);
  const name = staff.fullName ?? staff.username;

  const save = async () => {
    setError(null);
    try {
      await update.mutateAsync({ fullName: fullName.trim() || undefined, owner: canNameOwner ? owner : undefined, showOnWebsite: show, title: title.trim() || undefined, order: Number(order) });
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
          <Button onClick={() => void save()} loading={update.isPending} disabled={!/^\d{1,4}$/.test(order) || (show && fullName.trim() === "")}>
            Save
          </Button>
        </>
      }
    >
      <div className="space-y-5">
        <FormError message={error} />
        <TextField label="Full name" value={fullName} onChange={(e) => setFullName(e.target.value)} maxLength={120} autoComplete="off" />
        {(canNameOwner || staff.owner) && (
          <Switch
            checked={owner}
            onChange={setOwner}
            disabled={!canNameOwner}
            label="This is the gym's owner"
            description="Shown as “Owner & Founder” with a larger portrait. There is only one: choosing this moves the title from whoever has it now."
          />
        )}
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
