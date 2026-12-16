"use client";

import { useState } from "react";
import { LuMail, LuMapPin, LuMessageCircle, LuPencil, LuPhone, LuPlus, LuPower, LuTrash2 } from "react-icons/lu";
import {
  Badge,
  Button,
  Card,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  IconButton,
  ListSkeleton,
  PageHeader,
  useToast,
} from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useDeleteLocation, useLocations, useSetLocationActive } from "@/features/locations/hooks";
import { LocationFormModal } from "@/features/locations/LocationFormModal";
import { errorMessage } from "@/lib/api/errors";
import type { Location } from "@/lib/api/types";
import { formatPhone } from "@/lib/format";

export default function LocationsPage() {
  const { can } = useAuth();
  const toast = useToast();
  const canManage = can("LOCATION_MANAGE");
  const { data, isPending, isError, error, refetch } = useLocations();
  const setActive = useSetLocationActive();
  const remove = useDeleteLocation();
  const [deleting, setDeleting] = useState<Location | null>(null);
  const [editing, setEditing] = useState<Location | "new" | null>(null);
  const [toggling, setToggling] = useState<Location | null>(null);

  const confirmToggle = async () => {
    if (!toggling) {
      return;
    }
    try {
      await setActive.mutateAsync({ id: toggling.id, active: !toggling.active });
      toast.success(toggling.active ? `${toggling.name} deactivated` : `${toggling.name} activated`);
      setToggling(null);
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
      toast.success(`${deleting.name} deleted`);
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setDeleting(null);
    }
  };

  return (
    <>
      <PageHeader
        title="Locations"
        description={canManage ? "Your gym branches. Staff, members and prices belong to a location." : "The locations you work at."}
        actions={
          canManage && (
            <Button icon={<LuPlus className="size-4" />} onClick={() => setEditing("new")}>
              Add location
            </Button>
          )
        }
      />

      {isPending ? (
        <Card>
          <ListSkeleton rows={3} />
        </Card>
      ) : isError ? (
        <Card>
          <ErrorState message={errorMessage(error)} onRetry={() => void refetch()} />
        </Card>
      ) : data.length === 0 ? (
        <Card>
          <EmptyState icon={<LuMapPin />} title="No locations yet" description="Add your first branch to get started." />
        </Card>
      ) : (
        <div className="grid gap-6 md:grid-cols-2">
          {data.map((location) => (
            <Card key={location.id} className="flex flex-col">
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-lg font-bold tracking-tight">{location.name}</h2>
                    <Badge tone="accent">{location.code}</Badge>
                    {!location.active && <Badge tone="danger">Inactive</Badge>}
                  </div>
                  <p className="mt-2 text-sm text-muted">
                    {[location.addressLine, location.city, location.state, location.pincode, location.country !== "India" ? location.country : null].filter(Boolean).join(", ")}
                  </p>
                </div>
                {canManage && (
                  <div className="flex shrink-0 gap-1">
                    <IconButton label={`Edit ${location.name}`} onClick={() => setEditing(location)}>
                      <LuPencil className="size-4" />
                    </IconButton>
                    <IconButton label={location.active ? `Deactivate ${location.name}` : `Activate ${location.name}`} onClick={() => setToggling(location)}>
                      <LuPower className="size-4" />
                    </IconButton>
                    <IconButton label={`Delete ${location.name}`} onClick={() => setDeleting(location)} className="hover:text-danger">
                      <LuTrash2 className="size-4" />
                    </IconButton>
                  </div>
                )}
              </div>
              <dl className="mt-5 space-y-2.5 border-t border-line pt-5 text-sm">
                {location.phone && (
                  <div className="flex items-center gap-3">
                    <LuPhone className="size-4 text-muted" aria-hidden />
                    <dt className="sr-only">Phone</dt>
                    <dd>{formatPhone(location.phone)}</dd>
                  </div>
                )}
                {location.whatsappNumber && (
                  <div className="flex items-center gap-3">
                    <LuMessageCircle className="size-4 text-muted" aria-hidden />
                    <dt className="sr-only">WhatsApp</dt>
                    <dd>{formatPhone(location.whatsappNumber)} <span className="text-muted">(WhatsApp)</span></dd>
                  </div>
                )}
                {location.email && (
                  <div className="flex items-center gap-3">
                    <LuMail className="size-4 text-muted" aria-hidden />
                    <dt className="sr-only">Email</dt>
                    <dd>{location.email}</dd>
                  </div>
                )}
                {location.mapLink && (
                  <div className="flex items-center gap-3">
                    <LuMapPin className="size-4 text-muted" aria-hidden />
                    <dt className="sr-only">Map</dt>
                    <dd>
                      <a href={location.mapLink} target="_blank" rel="noreferrer" className="font-semibold text-accent-ink underline-offset-4 hover:underline">
                        Open in Google Maps
                      </a>
                    </dd>
                  </div>
                )}
              </dl>
            </Card>
          ))}
        </div>
      )}

      <LocationFormModal
        open={editing !== null}
        onClose={() => setEditing(null)}
        location={editing && editing !== "new" ? editing : undefined}
      />
      <ConfirmDialog
        open={toggling !== null}
        onClose={() => setToggling(null)}
        onConfirm={() => void confirmToggle()}
        loading={setActive.isPending}
        title={toggling?.active ? "Deactivate location?" : "Activate location?"}
        confirmLabel={toggling?.active ? "Deactivate" : "Activate"}
        tone={toggling?.active ? "danger" : "primary"}
      >
        {toggling?.active
          ? `${toggling.name} will no longer be available for new staff assignments or prices. Existing records are kept.`
          : `${toggling?.name} will be available again.`}
      </ConfirmDialog>
      <ConfirmDialog
        open={deleting !== null}
        onClose={() => setDeleting(null)}
        onConfirm={() => void confirmDelete()}
        loading={remove.isPending}
        title={`Delete ${deleting?.name ?? "location"}?`}
        confirmLabel="Delete"
      >
        This permanently removes the location and its prices. It is only possible for a location nobody works at and that has no history.
        Otherwise, deactivate it instead.
      </ConfirmDialog>
    </>
  );
}
