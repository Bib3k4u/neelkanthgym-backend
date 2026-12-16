"use client";

import { useState } from "react";
import { Button, FormError, Modal, Switch, TextField, useToast } from "@/components/ui";
import { useCreateStaff } from "@/features/staff/hooks";
import { LocationPicker } from "@/features/staff/LocationPicker";
import { staffApi } from "@/lib/api/staff";
import { errorMessage } from "@/lib/api/errors";

/**
 * Adds a coach who only appears on the website: a name, a title and a branch. They get no sign-in and no phone;
 * the photo is added from their card afterwards.
 */
export function AddTeamMemberModal({ open, onClose, defaultLocationId }: { open: boolean; onClose: () => void; defaultLocationId?: string }) {
  return open ? <Dialog onClose={onClose} defaultLocationId={defaultLocationId} /> : null;
}

function Dialog({ onClose, defaultLocationId }: { onClose: () => void; defaultLocationId?: string }) {
  const toast = useToast();
  const create = useCreateStaff();
  const [name, setName] = useState("");
  const [title, setTitle] = useState("");
  const [locationIds, setLocationIds] = useState<string[]>(defaultLocationId ? [defaultLocationId] : []);
  const [show, setShow] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const valid = name.trim().length > 0 && locationIds.length > 0;

  const save = async () => {
    setError(null);
    setSaving(true);
    try {
      const created = await create.mutateAsync({
        fullName: name.trim(),
        roles: ["TRAINER"],
        locationIds,
        loginEnabled: false,
      });
      try {
        await staffApi.updateWebsite(created.id, { showOnWebsite: show, title: title.trim() || undefined });
      } catch (e) {
        toast.error(`${name.trim()} was added, but the website details were not saved: ${errorMessage(e)}`);
      }
      toast.success(`${name.trim()} added. Now give them a photo.`);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      onClose={onClose}
      title="Add team member"
      description="For a coach who appears on the website. They cannot sign in. Add their photo from their card once they are added."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancel
          </Button>
          <Button onClick={() => void save()} loading={saving} disabled={!valid}>
            Add
          </Button>
        </>
      }
    >
      <div className="space-y-5">
        <FormError message={error} />
        <TextField label="Full name" required value={name} onChange={(e) => setName(e.target.value)} maxLength={120} autoComplete="off" />
        <TextField label="Title" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={80} hint="For example Zumba instructor" />
        <LocationPicker value={locationIds} onChange={setLocationIds} hint="The branch whose team shows this person." />
        <Switch checked={show} onChange={setShow} label="Show in “Our team”" description="You can hide them again any time." />
      </div>
    </Modal>
  );
}
