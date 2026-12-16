"use client";

import { useState } from "react";
import { Button, FormError, Modal, SelectField, Switch, useToast } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import type { Location } from "@/lib/api/types";
import { useCopyPricing } from "./hooks";

/** Start a new branch from another branch's prices instead of typing every cell. */
export function CopyPricingModal({ open, onClose, locations }: { open: boolean; onClose: () => void; locations: Location[] }) {
  return open ? <CopyPricingDialog onClose={onClose} locations={locations} /> : null;
}

function CopyPricingDialog({ onClose, locations }: { onClose: () => void; locations: Location[] }) {
  const toast = useToast();
  const copy = useCopyPricing();
  const [from, setFrom] = useState(locations[0]?.id ?? "");
  const [to, setTo] = useState(locations[1]?.id ?? "");
  const [overwrite, setOverwrite] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const invalid = !from || !to || from === to;

  const submit = async () => {
    setError(null);
    try {
      const r = await copy.mutateAsync({ from, to, overwrite });
      toast.success(`${r.plansCopied} plan${r.plansCopied === 1 ? "" : "s"} copied${r.plansSkipped ? `, ${r.plansSkipped} skipped` : ""}${r.feesCopied ? ", fees copied" : ""}`);
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <Modal
      open
      onClose={onClose}
      title="Copy prices"
      description="Copies offered plans, today's prices and the fees from one location to another."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={copy.isPending}>
            Cancel
          </Button>
          <Button onClick={() => void submit()} loading={copy.isPending} disabled={invalid}>
            Copy prices
          </Button>
        </>
      }
    >
      <div className="space-y-5">
        <FormError message={error} />
        <div className="grid gap-5 sm:grid-cols-2">
          <SelectField label="Copy from" value={from} onChange={(e) => setFrom(e.target.value)}>
            {locations.map((l) => (
              <option key={l.id} value={l.id}>
                {l.name}
              </option>
            ))}
          </SelectField>
          <SelectField label="Copy to" value={to} onChange={(e) => setTo(e.target.value)} error={from && from === to ? "Choose a different location" : undefined}>
            {locations.map((l) => (
              <option key={l.id} value={l.id}>
                {l.name}
              </option>
            ))}
          </SelectField>
        </div>
        <Switch
          checked={overwrite}
          onChange={setOverwrite}
          label="Replace prices that already exist"
          description="Off by default: plans already priced at the destination are left alone."
        />
      </div>
    </Modal>
  );
}
