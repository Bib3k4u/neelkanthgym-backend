"use client";

import { useRef, useState } from "react";
import { LuCamera, LuTrash2 } from "react-icons/lu";
import { Avatar, Button, useToast } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import { imageProblem, isMediaNotConfigured, mediaApi, type UploadReceipt } from "@/lib/api/media";

/**
 * A person's photo with Upload / Replace / Remove. The file goes straight to Cloudinary; `onUploaded`
 * receives the signed receipt and attaches it to the person on our server.
 */
export function PhotoUploader({
  name,
  photoUrl,
  onUploaded,
  onRemove,
  removing = false,
  disabled = false,
  showHint = true,
}: {
  name: string;
  photoUrl?: string;
  onUploaded: (receipt: UploadReceipt) => Promise<unknown>;
  onRemove: () => Promise<unknown>;
  removing?: boolean;
  disabled?: boolean;
  showHint?: boolean;
}) {
  const toast = useToast();
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | null>(null);

  const pick = async (file: File | undefined) => {
    if (!file) {
      return;
    }
    setProblem(null);
    const bad = imageProblem(file);
    if (bad) {
      setProblem(bad);
      return;
    }
    setBusy(true);
    try {
      const uploaded = await mediaApi.upload(file, "STAFF_PHOTO");
      await onUploaded({ publicId: uploaded.publicId, version: uploaded.version, signature: uploaded.signature });
      toast.success("Photo saved");
    } catch (error) {
      setProblem(isMediaNotConfigured(error) ? "Photo upload is not set up yet. Ask the owner to add the Cloudinary settings." : errorMessage(error));
    } finally {
      setBusy(false);
      if (input.current) {
        input.current.value = "";
      }
    }
  };

  const remove = async () => {
    setProblem(null);
    try {
      await onRemove();
      toast.success("Photo removed");
    } catch (error) {
      setProblem(errorMessage(error));
    }
  };

  return (
    <div className="flex flex-wrap items-center gap-4">
      <Avatar name={name} photoUrl={photoUrl} size="lg" className="size-20 text-2xl" />
      <div className="min-w-0">
        <div className="flex flex-wrap gap-2">
          <Button
            variant="secondary"
            size="sm"
            icon={<LuCamera className="size-4" />}
            loading={busy}
            disabled={disabled || removing}
            onClick={() => input.current?.click()}
          >
            {photoUrl ? "Replace photo" : "Upload photo"}
          </Button>
          {photoUrl && (
            <Button variant="ghost" size="sm" icon={<LuTrash2 className="size-4" />} loading={removing} disabled={disabled || busy} onClick={() => void remove()}>
              Remove
            </Button>
          )}
        </div>
        {showHint && <p className="mt-2 text-xs text-muted">JPG, PNG or WebP, up to 10 MB. A clear, front-facing photo works best.</p>}
        {problem && (
          <p role="alert" className="mt-2 text-sm text-danger">
            {problem}
          </p>
        )}
      </div>
      <input
        ref={input}
        type="file"
        accept="image/jpeg,image/png,image/webp"
        className="hidden"
        aria-label="Choose a photo"
        data-testid="photo-input"
        onChange={(e) => void pick(e.target.files?.[0])}
      />
    </div>
  );
}
