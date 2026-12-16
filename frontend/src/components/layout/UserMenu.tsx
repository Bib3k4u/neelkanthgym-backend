"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { LuChevronDown, LuLogOut, LuUser } from "react-icons/lu";
import { Avatar } from "@/components/ui";
import { useCurrentUser, useAuth } from "@/features/auth/AuthProvider";
import { cn } from "@/lib/cn";
import { ROLE_LABEL } from "@/lib/permissions";

export function UserMenu() {
  const user = useCurrentUser();
  const { signOut } = useAuth();
  const [open, setOpen] = useState(false);
  const root = useRef<HTMLDivElement>(null);
  const name = user.fullName ?? user.username;

  useEffect(() => {
    if (!open) {
      return;
    }
    const onPointer = (e: PointerEvent) => {
      if (!root.current?.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    document.addEventListener("pointerdown", onPointer);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("pointerdown", onPointer);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  return (
    <div ref={root} className="relative">
      <button
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        className="flex items-center gap-2.5 rounded-full py-1 pr-3 pl-1 transition hover:bg-glass"
      >
        <Avatar name={name} photoUrl={user.photoUrl} size="sm" />
        <span className="hidden text-left leading-tight sm:block">
          <span className="block max-w-40 truncate text-sm font-semibold">{name}</span>
          <span className="block text-xs text-muted">{user.roles.map((r) => ROLE_LABEL[r]).join(" · ")}</span>
        </span>
        <LuChevronDown className={cn("size-4 text-muted transition", open && "rotate-180")} aria-hidden />
      </button>

      {open && (
        <div role="menu" className="panel absolute right-0 z-50 mt-2 w-56 p-1.5 shadow-pop">
          <Link
            role="menuitem"
            href="/profile"
            onClick={() => setOpen(false)}
            className="flex h-10 items-center gap-3 rounded-lg px-3 text-sm font-medium transition hover:bg-glass"
          >
            <LuUser className="size-4 text-muted" aria-hidden /> My profile
          </Link>
          <button
            role="menuitem"
            type="button"
            onClick={() => void signOut()}
            className="flex h-10 w-full items-center gap-3 rounded-lg px-3 text-sm font-medium transition hover:bg-glass"
          >
            <LuLogOut className="size-4 text-muted" aria-hidden /> Sign out
          </button>
        </div>
      )}
    </div>
  );
}
