"use client";

import { useState } from "react";
import { Button, FormError, Modal, SelectField, Switch, TextField, useToast } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import type { Location } from "@/lib/api/types";
import type { GalleryImage } from "@/lib/api/website";
import { useUpdateGalleryImage } from "./hooks";

export function GalleryEditModal({
  image,
  locations,
  allowAllBranches,
  onClose,
}: {
  image: GalleryImage | null;
  locations: Location[];
  allowAllBranches: boolean;
  onClose: () => void;
}) {
  return image ? <Dialog image={image} locations={locations} allowAllBranches={allowAllBranches} onClose={onClose} /> : null;
}

function Dialog({
  image,
  locations,
  allowAllBranches,
  onClose,
}: {
  image: GalleryImage;
  locations: Location[];
  allowAllBranches: boolean;
  onClose: () => void;
}) {
  const toast = useToast();
  const update = useUpdateGalleryImage(image.id);
  const [caption, setCaption] = useState(image.caption ?? "");
  const [altText, setAltText] = useState(image.altText ?? "");
  const [locationId, setLocationId] = useState(image.locationId ?? "");
  const [published, setPublished] = useState(image.published);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    setError(null);
    try {
      await update.mutateAsync({
        caption: caption.trim() || undefined,
        altText: altText.trim() || undefined,
        locationId: locationId || undefined,
        published,
      });
      toast.success("Photo updated");
      onClose();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <Modal
      open
      onClose={onClose}
      title="Edit photo"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={update.isPending}>
            Cancel
          </Button>
          <Button onClick={() => void save()} loading={update.isPending}>
            Save
          </Button>
        </>
      }
    >
      <div className="space-y-5">
        <FormError message={error} />
        {/* eslint-disable-next-line @next/next/no-img-element -- CDN image */}
        <img src={image.urls.medium} alt={image.altText ?? image.caption ?? "Gallery photo"} className="max-h-56 w-full rounded-xl object-cover" />
        <TextField label="Caption" value={caption} onChange={(e) => setCaption(e.target.value)} maxLength={200} hint="Shown under the photo on the website" />
        <TextField
          label="Description for screen readers"
          value={altText}
          onChange={(e) => setAltText(e.target.value)}
          maxLength={200}
          hint="Helps visually impaired visitors and search engines. For example: Free weights area at Laxmi Nagar"
        />
        <SelectField label="Show at" value={locationId} onChange={(e) => setLocationId(e.target.value)}>
          {(allowAllBranches || !image.locationId) && (
            <option value="" disabled={!allowAllBranches}>
              Every branch
            </option>
          )}
          {locations.map((l) => (
            <option key={l.id} value={l.id}>
              {l.name}
            </option>
          ))}
        </SelectField>
        <Switch checked={published} onChange={setPublished} label="Visible on the website" description="Switch off to hide it without deleting." />
      </div>
    </Modal>
  );
}
