"use client";

import { useMemo } from "react";
import { PageHeader } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { TeamPhotos } from "@/features/website/TeamPhotos";

export default function TeamPhotosPage() {
  const { user, can } = useAuth();
  const isOwner = user?.roles.includes("SUPER_ADMIN") ?? false;
  const locationsQuery = useLocations();
  const mine = useMemo(() => {
    const all = (locationsQuery.data ?? []).filter((l) => l.active);
    return isOwner ? all : all.filter((l) => user?.locationIds.includes(l.id));
  }, [locationsQuery.data, isOwner, user]);

  if (!can("WEBSITE_MANAGE")) {
    return null;
  }
  return (
    <>
      <PageHeader title="Team photos" description="The owner and coaches shown in “Our team” on the website. Add people, change their name, title and photo, and choose who appears." />
      <TeamPhotos locations={mine} />
    </>
  );
}
