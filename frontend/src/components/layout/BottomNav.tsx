"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/cn";
import { useAuth } from "@/features/auth/AuthProvider";
import { isOnTab, visibleSections } from "./navigation";

/** The phone's tab bar: one thumb-reach button per section, pinned to the bottom like a mobile app. */
export function BottomNav() {
  const pathname = usePathname();
  const { can } = useAuth();
  const sections = visibleSections(can);

  return (
    <nav
      aria-label="Main"
      className="glass-bar fixed inset-x-0 bottom-0 z-30 border-t border-line pb-[env(safe-area-inset-bottom)] lg:hidden print:hidden"
    >
      <ul className="mx-auto flex max-w-xl items-stretch justify-around px-1.5">
        {sections.map(({ label, icon: Icon, href, tabs }) => {
          const active = tabs.some((t) => isOnTab(pathname, t.href));
          return (
            <li key={label} className="min-w-0 flex-1">
              <Link
                href={href}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "group flex h-16 flex-col items-center justify-center gap-1 rounded-xl text-[11px] font-semibold transition active:scale-95",
                  active ? "text-foreground" : "text-muted",
                )}
              >
                <span
                  className={cn(
                    "grid h-8 w-14 place-items-center rounded-full transition-all duration-300",
                    active ? "bg-accent text-ink shadow-[0_8px_20px_-10px_var(--accent)]" : "group-hover:bg-glass",
                  )}
                >
                  <Icon className="size-[22px]" aria-hidden />
                </span>
                <span className="max-w-full truncate px-0.5">{label}</span>
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
