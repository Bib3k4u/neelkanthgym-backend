"use client";

import { useMemo, useState } from "react";
import { LuChevronLeft, LuChevronRight, LuEyeOff, LuImages, LuPencil, LuTrash2 } from "react-icons/lu";
import { Badge, Card, CardHeader, ConfirmDialog, EmptyState, ErrorState, FilterSelect, IconButton, ListSkeleton, PageHeader, useToast } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { TeamPhotos } from "@/features/website/TeamPhotos";
import { GalleryEditModal } from "@/features/website/GalleryEditModal";
import { GalleryUploader } from "@/features/website/GalleryUploader";
import { useDeleteGalleryImage, useGallery, useReorderGallery } from "@/features/website/hooks";
import { errorMessage } from "@/lib/api/errors";
import type { GalleryImage } from "@/lib/api/website";

export default function GalleryPage() {
  const { user, can } = useAuth();
  const toast = useToast();
  const isOwner = user?.roles.includes("SUPER_ADMIN") ?? false;
  const locationsQuery = useLocations();
  const [tab, setTab] = useState<"photos" | "team">("photos");
  const [filter, setFilter] = useState("");
  const gallery = useGallery(filter || undefined);
  const reorder = useReorderGallery();
  const remove = useDeleteGalleryImage();
  const [editing, setEditing] = useState<GalleryImage | null>(null);
  const [deleting, setDeleting] = useState<GalleryImage | null>(null);

  const mine = useMemo(() => {
    const all = (locationsQuery.data ?? []).filter((l) => l.active);
    return isOwner ? all : all.filter((l) => user?.locationIds.includes(l.id));
  }, [locationsQuery.data, isOwner, user]);
  const nameOf = (id?: string) => (id ? (locationsQuery.data?.find((l) => l.id === id)?.name ?? "Branch") : "Every branch");

  const images = gallery.data ?? [];
  const editable = images.filter((i) => i.editable);

  const move = async (image: GalleryImage, by: -1 | 1) => {
    const ids = editable.map((i) => i.id);
    const from = ids.indexOf(image.id);
    const to = from + by;
    if (from < 0 || to < 0 || to >= ids.length) {
      return;
    }
    [ids[from], ids[to]] = [ids[to]!, ids[from]!];
    try {
      await reorder.mutateAsync(ids);
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  const confirmDelete = async () => {
    if (!deleting) {
      return;
    }
    try {
      await remove.mutateAsync(deleting.id);
      toast.success("Photo deleted");
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setDeleting(null);
    }
  };

  if (!can("WEBSITE_MANAGE")) {
    return null;
  }

  return (
    <>
      <PageHeader title="Gallery" description="The photos shown on the website: the gym, and the owner and team. Upload, replace, hide and reorder them here." />
      <div role="tablist" aria-label="Website photos" className="mb-6 flex gap-2">
        {([["photos", "Gym photos"], ["team", "Team photos"]] as const).map(([key, label]) => (
          <button
            key={key}
            role="tab"
            type="button"
            aria-selected={tab === key}
            onClick={() => setTab(key)}
            className={`h-11 flex-1 rounded-full border px-5 text-sm font-semibold transition sm:h-10 sm:flex-none ${tab === key ? "border-accent-ink/60 bg-accent/15 text-accent-ink" : "border-line text-muted hover:bg-glass hover:text-foreground"}`}
          >
            {label}
          </button>
        ))}
      </div>
      {tab === "team" ? <TeamPhotos locations={mine} /> : <div className="space-y-6">
        <GalleryUploader locations={mine} allowAllBranches={isOwner} initialLocationId={filter || undefined} key={filter} />

        <Card>
          <CardHeader
            title="Photos"
            description={images.length > 0 ? "The first photo is shown first on the website. Use the arrows to reorder." : undefined}
            actions={
              (locationsQuery.data?.length ?? 0) > 1 && (
                <FilterSelect aria-label="Filter by location" value={filter} onChange={(e) => setFilter(e.target.value)} className="w-full sm:w-52">
                  <option value="">All locations</option>
                  {(locationsQuery.data ?? []).map((l) => (
                    <option key={l.id} value={l.id}>
                      {l.name}
                    </option>
                  ))}
                </FilterSelect>
              )
            }
          />
          {gallery.isPending ? (
            <ListSkeleton rows={3} />
          ) : gallery.isError ? (
            <ErrorState message={errorMessage(gallery.error)} onRetry={() => void gallery.refetch()} />
          ) : images.length === 0 ? (
            <EmptyState icon={<LuImages />} title="No photos yet" description="Add your first photos above. They appear on the website gallery." />
          ) : (
            <ul className={`grid grid-cols-1 gap-4 min-[480px]:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 ${gallery.isPlaceholderData ? "opacity-60" : ""}`}>
              {images.map((image) => {
                const idx = editable.findIndex((e) => e.id === image.id);
                return (
                  <li key={image.id} data-testid="gallery-tile" className="overflow-hidden rounded-2xl border border-line bg-glass">
                    <div className="relative aspect-[4/3] bg-foreground/8">
                      {/* eslint-disable-next-line @next/next/no-img-element -- CDN image */}
                      <img
                        src={image.urls.thumb}
                        alt={image.altText ?? image.caption ?? "Gallery photo"}
                        loading="lazy"
                        className={`size-full object-cover ${image.published ? "" : "opacity-50"}`}
                      />
                      {!image.published && (
                        <Badge tone="warning" className="absolute top-2 left-2">
                          <LuEyeOff className="size-3" aria-hidden /> Hidden
                        </Badge>
                      )}
                    </div>
                    <div className="p-3.5">
                      <p className="truncate text-sm font-semibold">{image.caption ?? <span className="font-normal text-muted">No caption</span>}</p>
                      <p className="mt-0.5 truncate text-xs text-muted">{nameOf(image.locationId)}</p>
                      {image.editable ? (
                        <div className="mt-3 flex items-center justify-between">
                          <div className="flex">
                            <IconButton label="Move earlier" className="size-11 sm:size-9" disabled={idx <= 0 || reorder.isPending} onClick={() => void move(image, -1)}>
                              <LuChevronLeft className="size-5" />
                            </IconButton>
                            <IconButton label="Move later" className="size-11 sm:size-9" disabled={idx < 0 || idx >= editable.length - 1 || reorder.isPending} onClick={() => void move(image, 1)}>
                              <LuChevronRight className="size-5" />
                            </IconButton>
                          </div>
                          <div className="flex">
                            <IconButton label="Edit photo" className="size-11 sm:size-9" onClick={() => setEditing(image)}>
                              <LuPencil className="size-4" />
                            </IconButton>
                            <IconButton label="Delete photo" className="size-11 text-danger sm:size-9" onClick={() => setDeleting(image)}>
                              <LuTrash2 className="size-4" />
                            </IconButton>
                          </div>
                        </div>
                      ) : (
                        <p className="mt-3 text-xs text-muted">Managed by the owner</p>
                      )}
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </Card>
      </div>}

      <GalleryEditModal image={editing} locations={mine} allowAllBranches={isOwner} onClose={() => setEditing(null)} />
      <ConfirmDialog open={deleting !== null} onClose={() => setDeleting(null)} onConfirm={() => void confirmDelete()} loading={remove.isPending} title="Delete this photo?" confirmLabel="Delete">
        It is removed from the website and from image storage. This cannot be undone.
      </ConfirmDialog>
    </>
  );
}
