"use client";

import { useMemo, useState } from "react";
import { LuEye, LuEyeOff, LuMegaphone, LuPencil, LuPlus, LuTrash2 } from "react-icons/lu";
import {
  Badge,
  Button,
  Card,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  FilterSelect,
  IconButton,
  ListSkeleton,
  PageHeader,
  Table,
  Td,
  Th,
  Tr,
  useToast,
} from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useLocations } from "@/features/locations/hooks";
import { useDeleteNotice, useNotices, usePublishNotice } from "@/features/website/hooks";
import { KIND_LABEL, noticeDates, STATUS_LABEL, STATUS_TONE } from "@/features/website/noticeLabels";
import { NoticeFormModal } from "@/features/website/NoticeFormModal";
import { errorMessage } from "@/lib/api/errors";
import type { Notice, NoticeStatus } from "@/lib/api/website";
import { formatDate } from "@/lib/format";

const STATUSES: NoticeStatus[] = ["LIVE", "SCHEDULED", "DRAFT", "ENDED"];

export default function NoticesPage() {
  const { user, can } = useAuth();
  const toast = useToast();
  const isOwner = user?.roles.includes("SUPER_ADMIN") ?? false;
  const locationsQuery = useLocations();
  const [status, setStatus] = useState<"" | NoticeStatus>("");
  const [locationId, setLocationId] = useState("");
  const notices = useNotices({ status: status || undefined, locationId: locationId || undefined });
  const publish = usePublishNotice();
  const remove = useDeleteNotice();
  const [form, setForm] = useState<Notice | "new" | null>(null);
  const [deleting, setDeleting] = useState<Notice | null>(null);

  const mine = useMemo(() => {
    const all = (locationsQuery.data ?? []).filter((l) => l.active);
    return isOwner ? all : all.filter((l) => user?.locationIds.includes(l.id));
  }, [locationsQuery.data, isOwner, user]);
  const nameOf = (id?: string) => (id ? (locationsQuery.data?.find((l) => l.id === id)?.name ?? "Branch") : "Every branch");

  const toggle = async (n: Notice) => {
    try {
      await publish.mutateAsync({ id: n.id, publish: !n.published });
      toast.success(n.published ? "Taken down from the website" : "Published");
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
      toast.success("Notice deleted");
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setDeleting(null);
    }
  };

  if (!can("NOTICE_MANAGE")) {
    return null;
  }

  const list = notices.data ?? [];

  const actions = (n: Notice) =>
    n.editable ? (
      <div className="flex items-center justify-end gap-1">
        <IconButton label={n.published ? "Take down" : "Publish"} className="size-11 sm:size-9" disabled={publish.isPending} onClick={() => void toggle(n)}>
          {n.published ? <LuEyeOff className="size-4" /> : <LuEye className="size-4" />}
        </IconButton>
        <IconButton label="Edit notice" className="size-11 sm:size-9" onClick={() => setForm(n)}>
          <LuPencil className="size-4" />
        </IconButton>
        <IconButton label="Delete notice" className="size-11 text-danger sm:size-9" onClick={() => setDeleting(n)}>
          <LuTrash2 className="size-4" />
        </IconButton>
      </div>
    ) : (
      <span className="text-xs text-muted">Managed by the owner</span>
    );

  return (
    <>
      <PageHeader
        title="Notices"
        description="Announcements for the website: closures, holidays, offers. Visitors see a notice only while it is published and within its dates."
        actions={
          <Button icon={<LuPlus className="size-4" />} onClick={() => setForm("new")}>
            New notice
          </Button>
        }
      />
      <Card>
        <div className="mb-5 flex flex-col gap-3 sm:flex-row">
          <FilterSelect aria-label="Filter by status" value={status} onChange={(e) => setStatus(e.target.value as "" | NoticeStatus)} className="sm:w-52">
            <option value="">Every status</option>
            {STATUSES.map((s) => (
              <option key={s} value={s}>
                {STATUS_LABEL[s]}
              </option>
            ))}
          </FilterSelect>
          {(locationsQuery.data?.length ?? 0) > 1 && (
            <FilterSelect aria-label="Filter by location" value={locationId} onChange={(e) => setLocationId(e.target.value)} className="sm:w-52">
              <option value="">All locations</option>
              {(locationsQuery.data ?? []).map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name}
                </option>
              ))}
            </FilterSelect>
          )}
        </div>

        {notices.isPending ? (
          <ListSkeleton rows={4} />
        ) : notices.isError ? (
          <ErrorState message={errorMessage(notices.error)} onRetry={() => void notices.refetch()} />
        ) : list.length === 0 ? (
          <EmptyState
            icon={<LuMegaphone />}
            title={status || locationId ? "No notices match" : "No notices yet"}
            description={status || locationId ? "Try a different filter." : "Post a closure, holiday or offer and it shows on the website."}
            action={
              !status && !locationId && (
                <Button icon={<LuPlus className="size-4" />} onClick={() => setForm("new")}>
                  New notice
                </Button>
              )
            }
          />
        ) : (
          <div className={notices.isPlaceholderData ? "opacity-60" : undefined}>
            <ul className="space-y-3 md:hidden">
              {list.map((n) => (
                <li key={n.id} data-testid="notice-row" className="rounded-2xl border border-line p-4">
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone={STATUS_TONE[n.status]}>{STATUS_LABEL[n.status]}</Badge>
                    <Badge>{KIND_LABEL[n.kind]}</Badge>
                  </div>
                  <p className="mt-2.5 font-semibold break-words">{n.title}</p>
                  <p className="mt-1 text-sm break-words text-muted">{n.body}</p>
                  <p className="mt-2 text-xs text-muted">
                    {nameOf(n.locationId)} · {noticeDates(n.startsOn, n.endsOn, formatDate)}
                  </p>
                  <div className="mt-3 border-t border-line pt-2">{actions(n)}</div>
                </li>
              ))}
            </ul>
            <div className="hidden md:block">
              <Table>
                <thead>
                  <tr>
                    <Th>Notice</Th>
                    <Th>Shown at</Th>
                    <Th>Dates</Th>
                    <Th>Status</Th>
                    <Th className="text-right">Actions</Th>
                  </tr>
                </thead>
                <tbody>
                  {list.map((n) => (
                    <Tr key={n.id} data-testid="notice-row">
                      <Td className="max-w-md">
                        <p className="font-semibold break-words">{n.title}</p>
                        <p className="mt-0.5 line-clamp-2 text-xs text-muted">{n.body}</p>
                        <Badge className="mt-1.5">{KIND_LABEL[n.kind]}</Badge>
                      </Td>
                      <Td>{nameOf(n.locationId)}</Td>
                      <Td className="whitespace-nowrap">{noticeDates(n.startsOn, n.endsOn, formatDate)}</Td>
                      <Td>
                        <Badge tone={STATUS_TONE[n.status]}>{STATUS_LABEL[n.status]}</Badge>
                      </Td>
                      <Td>{actions(n)}</Td>
                    </Tr>
                  ))}
                </tbody>
              </Table>
            </div>
          </div>
        )}
      </Card>

      <NoticeFormModal
        open={form !== null}
        notice={form === "new" || form === null ? undefined : form}
        locations={mine}
        allowAllBranches={isOwner}
        onClose={() => setForm(null)}
      />
      <ConfirmDialog open={deleting !== null} onClose={() => setDeleting(null)} onConfirm={() => void confirmDelete()} loading={remove.isPending} title="Delete this notice?" confirmLabel="Delete">
        It disappears from the website straight away. This cannot be undone. To keep it for later, take it down instead.
      </ConfirmDialog>
    </>
  );
}
