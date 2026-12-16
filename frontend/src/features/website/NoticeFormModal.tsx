"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button, FormError, Modal, SelectField, Switch, TextareaField, TextField, useToast } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import type { Location } from "@/lib/api/types";
import type { Notice, NoticeKind } from "@/lib/api/website";
import { applyServerErrors } from "@/lib/forms";
import { todayIso } from "@/lib/format";
import { useCreateNotice, useUpdateNotice } from "./hooks";
import { KIND_LABEL, KIND_ORDER } from "./noticeLabels";

export const noticeSchema = z
  .object({
    title: z.string().trim().min(1, "Enter a title").max(120, "At most 120 characters"),
    body: z.string().trim().min(1, "Write the message").max(1000, "At most 1000 characters"),
    kind: z.enum(["INFO", "CLOSURE", "HOLIDAY", "OFFER"]),
    locationId: z.string(),
    startsOn: z.string().min(1, "Choose the first day"),
    endsOn: z.string(),
  })
  .superRefine((v, ctx) => {
    if (v.endsOn && v.startsOn && v.endsOn < v.startsOn) {
      ctx.addIssue({ code: "custom", path: ["endsOn"], message: "Cannot be before the first day" });
    }
  });
export type NoticeValues = z.infer<typeof noticeSchema>;
const FIELDS = ["title", "body", "kind", "locationId", "startsOn", "endsOn"] as const;

export function NoticeFormModal({
  open,
  notice,
  locations,
  allowAllBranches,
  onClose,
}: {
  open: boolean;
  notice?: Notice;
  locations: Location[];
  allowAllBranches: boolean;
  onClose: () => void;
}) {
  return open ? <Dialog notice={notice} locations={locations} allowAllBranches={allowAllBranches} onClose={onClose} /> : null;
}

function Dialog({
  notice,
  locations,
  allowAllBranches,
  onClose,
}: {
  notice?: Notice;
  locations: Location[];
  allowAllBranches: boolean;
  onClose: () => void;
}) {
  const toast = useToast();
  const create = useCreateNotice();
  const update = useUpdateNotice(notice?.id ?? "");
  const [publishNow, setPublishNow] = useState(notice?.published ?? true);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<NoticeValues>({
    resolver: zodResolver(noticeSchema),
    defaultValues: {
      title: notice?.title ?? "",
      body: notice?.body ?? "",
      kind: (notice?.kind ?? "INFO") as NoticeKind,
      locationId: notice ? (notice.locationId ?? "") : allowAllBranches ? "" : (locations[0]?.id ?? ""),
      startsOn: notice?.startsOn ?? todayIso(),
      endsOn: notice?.endsOn ?? "",
    },
  });
  const pending = create.isPending || update.isPending;

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null);
    const input = {
      title: v.title,
      body: v.body,
      kind: v.kind,
      startsOn: v.startsOn,
      endsOn: v.endsOn || undefined,
      locationId: v.locationId || undefined,
    };
    try {
      if (notice) {
        await update.mutateAsync({ ...input, published: notice.published });
        toast.success("Notice updated");
      } else {
        await create.mutateAsync({ ...input, published: publishNow });
        toast.success(publishNow ? "Notice published" : "Notice saved as a draft");
      }
      onClose();
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS) ?? errorMessage(error));
    }
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={notice ? "Edit notice" : "New notice"}
      description="Shown on the website between the first and last day."
      size="md"
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={pending}>
            Cancel
          </Button>
          <Button onClick={() => void onSubmit()} loading={pending}>
            {notice ? "Save changes" : publishNow ? "Publish notice" : "Save draft"}
          </Button>
        </>
      }
    >
      <form onSubmit={onSubmit} noValidate className="space-y-5">
        <FormError message={formError} />
        <TextField label="Title" required maxLength={120} error={errors.title?.message} {...register("title")} />
        <TextareaField label="Message" required rows={4} maxLength={1000} error={errors.body?.message} {...register("body")} />
        <div className="grid gap-5 sm:grid-cols-2">
          <SelectField label="Type" error={errors.kind?.message} {...register("kind")}>
            {KIND_ORDER.map((k) => (
              <option key={k} value={k}>
                {KIND_LABEL[k]}
              </option>
            ))}
          </SelectField>
          <SelectField label="Show at" error={errors.locationId?.message} {...register("locationId")}>
            {(allowAllBranches || (notice && !notice.locationId)) && (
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
          <TextField label="First day" type="date" required error={errors.startsOn?.message} {...register("startsOn")} />
          <TextField label="Last day" type="date" hint="Leave empty to keep it up until you remove it" error={errors.endsOn?.message} {...register("endsOn")} />
        </div>
        {!notice && (
          <Switch checked={publishNow} onChange={setPublishNow} label="Publish now" description="Turn off to save a draft and publish later." />
        )}
      </form>
    </Modal>
  );
}
