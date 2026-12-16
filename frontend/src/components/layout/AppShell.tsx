"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { Brand, ThemeToggle } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { BottomNav } from "./BottomNav";
import { isOnTab, visibleSections } from "./navigation";
import { SectionTabs } from "./SectionTabs";
import { Sidebar } from "./Sidebar";
import { UserMenu } from "./UserMenu";

/**
 * Sidebar on a computer, tab bar at the bottom on a phone, a sticky top bar, and the page content area
 * (one max width and padding for every page). Pages of one section share a row of tabs at the top.
 */
export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const { can } = useAuth();
  const section = visibleSections(can).find((s) => s.tabs.some((t) => isOnTab(pathname, t.href)));

  return (
    <div className="min-h-dvh">
      <Sidebar />
      <div className="lg:pl-64 print:pl-0">
        <header className="glass-bar sticky top-0 z-20 flex h-16 items-center justify-between gap-3 px-4 sm:px-6 lg:px-8 print:hidden">
          <Link href="/dashboard" aria-label="Dashboard" className="lg:hidden">
            <Brand className="h-10" priority />
          </Link>
          <div className="ml-auto flex items-center gap-1.5">
            <ThemeToggle />
            <UserMenu />
          </div>
        </header>
        <main className="mx-auto w-full max-w-[1280px] px-4 py-6 pb-[calc(6rem+env(safe-area-inset-bottom))] sm:px-6 sm:py-8 sm:pb-[calc(6rem+env(safe-area-inset-bottom))] lg:px-8 lg:pb-8 print:max-w-none print:p-0">
          {section && <SectionTabs section={section} pathname={pathname} />}
          {children}
        </main>
      </div>
      <BottomNav />
    </div>
  );
}
