"use client";

import { useRef, useState } from "react";
import { LuCircleAlert, LuCircleCheck, LuImagePlus, LuLoaderCircle } from "react-icons/lu";
import { Card, CardHeader, SelectField } from "@/components/ui";
import { cn } from "@/lib/cn";
import { errorMessage } from "@/lib/api/errors";
import { imageProblem, isMediaNotConfigured, mediaApi } from "@/lib/api/media";
import type { Location } from "@/lib/api/types";
import { toAddInput } from "@/lib/api/website";
import { useAddGalleryImage } from "./hooks";

interface Item {
  key: number;
  name: string;
  state: "uploading" | "done" | "failed";
  message?: string;
}

/** Choose or drop several photos; each is sent to Cloudinary and then added to the gallery, one after another. */
export function GalleryUploader({
  locations,
  allowAllBranches,
  initialLocationId,
}: {
  locations: Location[];
  /** Only the owner may add photos that show for every branch. */
  allowAllBranches: boolean;
  initialLocationId?: string;
}) {
  const add = useAddGalleryImage();
  const input = useRef<HTMLInputElement>(null);
  const counter = useRef(0);
  const [picked, setPicked] = useState<string | undefined>(initialLocationId);
  // Until a choice is made, use the first branch (or "every branch" for the owner). Derived, not stored,
  // because the branch list may still be loading when this first renders.
  const target = picked ?? (allowAllBranches ? "" : (locations[0]?.id ?? ""));
  const [items, setItems] = useState<Item[]>([]);
  const [dragging, setDragging] = useState(false);
  const [notSetUp, setNotSetUp] = useState(false);

  const patch = (key: number, change: Partial<Item>) => setItems((prev) => prev.map((i) => (i.key === key ? { ...i, ...change } : i)));

  const handle = async (files: File[]) => {
    const queue = files.map((file) => ({ file, key: ++counter.current }));
    setItems((prev) => [...queue.map(({ file, key }): Item => ({ key, name: file.name, state: "uploading" })), ...prev].slice(0, 12));
    for (const { file, key } of queue) {
      const problem = imageProblem(file);
      if (problem) {
        patch(key, { state: "failed", message: problem });
        continue;
      }
      try {
        const uploaded = await mediaApi.upload(file, "GALLERY");
        await add.mutateAsync(toAddInput(uploaded, { locationId: target || undefined, published: true }));
        patch(key, { state: "done" });
      } catch (error) {
        if (isMediaNotConfigured(error)) {
          setNotSetUp(true);
          patch(key, { state: "failed", message: "Image storage is not set up yet" });
        } else {
          patch(key, { state: "failed", message: errorMessage(error) });
        }
      }
    }
  };

  const onFiles = (list: FileList | null) => {
    if (list && list.length > 0) {
      void handle(Array.from(list));
    }
    if (input.current) {
      input.current.value = "";
    }
  };

  return (
    <Card>
      <CardHeader title="Add photos" description="Choose several at once. They go to the website gallery straight away; you can hide or reorder them below." />
      <div className="space-y-4">
        {notSetUp && (
          <p role="alert" className="rounded-xl border border-warning/40 bg-warning/10 p-3.5 text-sm">
            Image storage is not set up yet. Ask the owner to add the Cloudinary settings to the server, then try again.
          </p>
        )}
        <SelectField label="Show at" value={target} onChange={(e) => setPicked(e.target.value)} className="sm:max-w-xs">
          {allowAllBranches && <option value="">Every branch</option>}
          {locations.map((l) => (
            <option key={l.id} value={l.id}>
              {l.name}
            </option>
          ))}
        </SelectField>
        <div
          onDragOver={(e) => {
            e.preventDefault();
            setDragging(true);
          }}
          onDragLeave={() => setDragging(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragging(false);
            onFiles(e.dataTransfer.files);
          }}
          className={cn(
            "flex flex-col items-center rounded-2xl border-2 border-dashed px-4 py-8 text-center transition",
            dragging ? "border-accent-ink bg-accent/10" : "border-line",
          )}
        >
          <LuImagePlus className="mb-3 size-8 text-muted" aria-hidden />
          <button
            type="button"
            onClick={() => input.current?.click()}
            className="inline-flex h-11 items-center rounded-full bg-accent px-6 text-sm font-semibold text-ink hover:brightness-105"
          >
            Choose photos
          </button>
          <p className="mt-3 text-xs text-muted">or drop them here. JPG, PNG or WebP, up to 10 MB each.</p>
          <input
            ref={input}
            type="file"
            multiple
            accept="image/jpeg,image/png,image/webp"
            className="hidden"
            aria-label="Choose photos"
            data-testid="gallery-input"
            onChange={(e) => onFiles(e.target.files)}
          />
        </div>
        {items.length > 0 && (
          <ul className="space-y-2" aria-live="polite">
            {items.map((item) => (
              <li key={item.key} className="flex items-start gap-2.5 text-sm">
                {item.state === "uploading" && <LuLoaderCircle className="mt-0.5 size-4 shrink-0 animate-spin text-muted" aria-hidden />}
                {item.state === "done" && <LuCircleCheck className="mt-0.5 size-4 shrink-0 text-success" aria-hidden />}
                {item.state === "failed" && <LuCircleAlert className="mt-0.5 size-4 shrink-0 text-danger" aria-hidden />}
                <span className="min-w-0 break-words">
                  <span className="font-medium">{item.name}</span>
                  {item.state === "done" && <span className="text-muted"> added</span>}
                  {item.message && <span className="text-danger"> {item.message}</span>}
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </Card>
  );
}
