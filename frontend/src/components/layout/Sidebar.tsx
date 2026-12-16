"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Brand } from "@/components/ui";
import { cn } from "@/lib/cn";
import { useAuth } from "@/features/auth/AuthProvider";
import { isOnTab, visibleSections } from "./navigation";

/** Desktop sidebar. On a phone the bottom bar takes its place. */
export function Sidebar() {
  const pathname = usePathname();
  const { can } = useAuth();
  const sections = visibleSections(can);

  return (
    <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-line bg-surface lg:flex print:hidden">
      <div className="flex h-20 items-center border-b border-line px-5">
        <Link href="/dashboard" aria-label="Dashboard">
          <Brand className="h-12" />
        </Link>
      </div>

      <nav aria-label="Main" className="flex-1 space-y-1 overflow-y-auto p-4">
        {sections.map(({ label, href, icon: Icon, tabs }) => {
          const active = tabs.some((t) => isOnTab(pathname, t.href));
          return (
            <Link
              key={label}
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
  );
}
