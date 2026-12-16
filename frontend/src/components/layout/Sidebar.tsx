"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { LuX } from "react-icons/lu";
import { Brand, IconButton } from "@/components/ui";
import { cn } from "@/lib/cn";
import { useAuth } from "@/features/auth/AuthProvider";
import { NAV_ITEMS } from "./navigation";

export function Sidebar({ open, onClose }: { open: boolean; onClose: () => void }) {
  const pathname = usePathname();
  const { can } = useAuth();
  const items = NAV_ITEMS.filter(
    (item) => (!item.permission || can(item.permission)) && (!item.anyPermission || item.anyPermission.some(can)),
  );

  return (
    <>
      <div
        aria-hidden
        onClick={onClose}
        className={cn(
          "fixed inset-0 z-40 bg-black/60 backdrop-blur-sm transition-opacity lg:hidden",
          open ? "opacity-100" : "pointer-events-none opacity-0",
        )}
      />
      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-50 flex print:hidden w-72 flex-col border-r border-line bg-surface transition-transform duration-300 lg:z-30 lg:w-64 lg:translate-x-0",
          open ? "translate-x-0" : "-translate-x-full",
        )}
      >
        <div className="flex h-20 items-center justify-between gap-2 border-b border-line px-5">
          <Link href="/dashboard" aria-label="Dashboard">
            <Brand className="h-12" />
          </Link>
          <IconButton label="Close menu" onClick={onClose} className="lg:hidden">
            <LuX className="size-5" />
          </IconButton>
        </div>

        <nav aria-label="Main" className="flex-1 space-y-1 overflow-y-auto p-4">
          {items.map(({ label, href, icon: Icon }) => {
            const active = pathname === href || pathname.startsWith(`${href}/`);
            return (
              <Link
                key={href}
                href={href}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "flex h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-semibold transition",
                  active ? "bg-accent text-ink shadow-[0_8px_24px_-14px_var(--accent)]" : "text-muted hover:bg-glass hover:text-foreground",
                )}
              >
                <Icon className="size-5" aria-hidden />
                {label}
              </Link>
            );
          })}
        </nav>

        <p className="border-t border-line px-5 py-4 text-xs text-muted">Neelkanth Gym · Staff console</p>
      </aside>
    </>
  );
}
