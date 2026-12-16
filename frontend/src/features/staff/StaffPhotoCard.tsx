"use client";

import { Card, CardHeader } from "@/components/ui";
import { PhotoUploader } from "@/features/media/PhotoUploader";
import type { Staff } from "@/lib/api/types";
import { useRemoveStaffPhoto, useSetStaffPhoto } from "./hooks";

/** Photo only, for website managers who cannot edit the rest of a person's profile. */
export function StaffPhotoCard({ staff }: { staff: Staff }) {
  const setPhoto = useSetStaffPhoto(staff.id);
  const removePhoto = useRemoveStaffPhoto(staff.id);
  return (
    <Card>
      <CardHeader title="Photo" description="Shown on the website when this person is in “Our team”." />
      <PhotoUploader
        name={staff.fullName ?? staff.username}
        photoUrl={staff.photoUrl}
        onUploaded={(receipt) => setPhoto.mutateAsync(receipt)}
        onRemove={() => removePhoto.mutateAsync()}
        removing={removePhoto.isPending}
      />
    </Card>
  );
}
