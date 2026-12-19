"use client";

import {
  closestCenter,
  DndContext,
  KeyboardSensor,
  PointerSensor,
  useSensor,
  useSensors,
  type DragEndEvent,
} from "@dnd-kit/core";
import {
  arrayMove,
  SortableContext,
  sortableKeyboardCoordinates,
  useSortable,
  verticalListSortingStrategy,
} from "@dnd-kit/sortable";
import { CSS } from "@dnd-kit/utilities";
import Link from "next/link";
import { useState } from "react";
import { LuGripVertical, LuTrash2 } from "react-icons/lu";
import { Avatar, Badge, useToast } from "@/components/ui";
import { errorMessage } from "@/lib/api/errors";
import type { Staff } from "@/lib/api/types";
import { cn } from "@/lib/cn";
import { formatPhone } from "@/lib/format";
import { RoleBadges, StaffStatusBadges } from "./StaffBadges";
import { useReorderStaffForWebsite } from "./hooks";

interface Props {
  /** Heading of the section, for example "Laxmi Nagar". */
  title: string;
  subtitle?: string;
  staff: Staff[];
  /** Dragging changes the order on the website; off while a search or filter hides some people. */
  canReorder: boolean;
  canDelete: boolean;
  meId?: string;
  onDelete: (staff: { id: string; name: string }) => void;
}

/** The website shows the owner first, then everyone by this order, then by name. */
export function byWebsiteOrder(a: Staff, b: Staff): number {
  return (
    Number(b.owner) - Number(a.owner) ||
    a.websiteOrder - b.websiteOrder ||
    (a.fullName ?? a.username).localeCompare(b.fullName ?? b.username)
  );
}

export function StaffBranchList({ title, subtitle, staff, canReorder, canDelete, meId, onDelete }: Props) {
  const toast = useToast();
  const reorder = useReorderStaffForWebsite();
  const [items, setItems] = useState(staff);
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 6 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  );

  // The owner always leads on the website, so the owner row is fixed and cannot be dragged.
  const draggable = (s: Staff) => canReorder && !s.owner;

  function onDragEnd({ active, over }: DragEndEvent) {
    if (!over || active.id === over.id) {
      return;
    }
    const from = items.findIndex((s) => s.id === active.id);
    const to = items.findIndex((s) => s.id === over.id);
    if (from < 0 || to < 0 || items[to]?.owner) {
      return;
    }
    const next = arrayMove(items, from, to);
    setItems(next);
    reorder.mutate(
      next.map((s) => s.id),
      {
        onError: (e) => {
          setItems(items);
          toast.error(errorMessage(e));
        },
      },
    );
  }

  return (
    <section aria-label={title}>
      <div className="mb-3 flex items-baseline justify-between gap-3">
        <h2 className="text-lg font-bold tracking-tight">
          {title} <span className="text-sm font-medium text-muted">· {items.length}</span>
        </h2>
        {subtitle && <p className="text-right text-xs text-muted">{subtitle}</p>}
      </div>
      <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={onDragEnd}>
        <SortableContext items={items.map((s) => s.id)} strategy={verticalListSortingStrategy}>
          <ul className="divide-y divide-line overflow-hidden rounded-2xl border border-line bg-surface/40">
            {items.map((s, index) => (
              <StaffRow
                key={s.id}
                staff={s}
                position={index + 1}
                draggable={draggable(s)}
                showPosition={canReorder}
                canDelete={canDelete && s.id !== meId}
                onDelete={onDelete}
              />
            ))}
          </ul>
        </SortableContext>
      </DndContext>
    </section>
  );
}

function StaffRow({
  staff: s,
  position,
  draggable,
  showPosition,
  canDelete,
  onDelete,
}: {
  staff: Staff;
  position: number;
  draggable: boolean;
  showPosition: boolean;
  canDelete: boolean;
  onDelete: Props["onDelete"];
}) {
  const { attributes, listeners, setNodeRef, setActivatorNodeRef, transform, transition, isDragging } = useSortable({
    id: s.id,
    disabled: !draggable,
  });
  const name = s.fullName ?? s.username;
  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Translate.toString(transform), transition }}
      className={cn("relative flex items-center gap-2 bg-background px-2 py-3 sm:gap-3 sm:px-3", isDragging && "z-10 rounded-xl shadow-pop ring-2 ring-accent")}
    >
      {showPosition && (
        <button
          type="button"
          ref={setActivatorNodeRef}
          disabled={!draggable}
          aria-label={draggable ? `Drag to reorder ${name}. Currently number ${position}` : `${name} is always first on the website`}
          className={cn(
            "grid size-11 shrink-0 touch-none place-items-center rounded-lg text-muted",
            draggable ? "cursor-grab hover:bg-foreground/[0.06] active:cursor-grabbing" : "opacity-30",
          )}
          {...attributes}
          {...listeners}
        >
          <LuGripVertical className="size-5" />
        </button>
      )}
      <Link href={`/staff/${s.id}`} className="flex min-w-0 flex-1 items-center gap-3 py-1 hover:text-accent-ink">
        <Avatar name={name} photoUrl={s.photoUrl} />
        <span className="min-w-0 flex-1 space-y-1">
          <span className="flex items-center gap-2">
            <span className="truncate font-semibold">{name}</span>
            {s.owner && <Badge tone="accent">Owner</Badge>}
            {s.showOnWebsite && (
              <span className="shrink-0 rounded-full border border-line px-2 py-0.5 text-[11px] font-medium text-muted">
                Website{showPosition && !s.owner ? ` #${position}` : ""}
              </span>
            )}
          </span>
          <span className="block truncate text-sm font-normal text-muted">
            {s.phone ? `${formatPhone(s.phone)} · ` : ""}@{s.username}
          </span>
          <span className="flex flex-wrap items-center gap-1.5">
            <RoleBadges roles={s.roles} />
            <StaffStatusBadges staff={s} />
          </span>
        </span>
      </Link>
      {canDelete && (
        <button
          type="button"
          aria-label={`Delete ${name}`}
          onClick={() => onDelete({ id: s.id, name })}
          className="grid size-11 shrink-0 place-items-center rounded-lg text-muted transition hover:bg-danger/10 hover:text-danger"
        >
          <LuTrash2 className="size-4" />
        </button>
      )}
    </li>
  );
}
