"use client";

import { useState } from "react";
import { Button, Card, CardHeader, FormError, Switch, TextField, useToast } from "@/components/ui";
import type { Staff } from "@/lib/api/types";
import { errorMessage } from "@/lib/api/errors";
import { useUpdateStaffWebsite } from "./hooks";

/** Whether this person appears in the "Our team" section of the public website, and under what title. */
export function WebsiteCard({ staff }: { staff: Staff }) {
  const toast = useToast();
  const update = useUpdateStaffWebsite(staff.id);
  const [show, setShow] = useState(staff.showOnWebsite);
  const [title, setTitle] = useState(staff.websiteTitle ?? "");
  const [order, setOrder] = useState(String(staff.websiteOrder));
  const [error, setError] = useState<string | null>(null);

  const dirty = show !== staff.showOnWebsite || title.trim() !== (staff.websiteTitle ?? "") || order !== String(staff.websiteOrder);
  const orderValid = /^\d{1,4}$/.test(order);

  const save = async () => {
    setError(null);
    try {
      await update.mutateAsync({ showOnWebsite: show, title: title.trim() || undefined, order: Number(order) });
      toast.success(show ? "Shown on the website" : "Hidden from the website");
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <Card>
      <CardHeader title="Website" description="The public site shows their photo, name, title and bio. Phone and email are never shown." />
      <div className="space-y-5">
        <FormError message={error} />
        <Switch checked={show} onChange={setShow} label="Show in “Our team”" description="Needs a full name. A photo and short bio make it look best." />
        {show && (
          <div className="grid gap-5 sm:grid-cols-2">
            <TextField label="Title" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={80} hint="For example Founder or Head trainer" />
            <TextField
              label="Position"
              inputMode="numeric"
              value={order}
              onChange={(e) => setOrder(e.target.value.replace(/\D/g, "").slice(0, 4))}
              error={orderValid ? undefined : "Enter a number"}
              hint="Smaller numbers come first"
            />
          </div>
        )}
        <div className="flex justify-end">
          <Button onClick={() => void save()} loading={update.isPending} disabled={!dirty || !orderValid}>
            Save website details
          </Button>
        </div>
      </div>
    </Card>
  );
}
