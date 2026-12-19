"use client";

import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { ThemeToggle } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { useInvalidFormToast } from "@/lib/useInvalidFormToast";
import { BottomNav } from "./BottomNav";
import { isOnTab, visibleSections } from "./navigation";
import { SectionTabs } from "./SectionTabs";
import { Sidebar } from "./Sidebar";
import { UserMenu } from "./UserMenu";

/**
 * Sidebar and a top bar on a computer; on a phone only a tab bar at the bottom (no top bar), and the page content area
 * (one max width and padding for every page). Pages of one section share a row of tabs at the top.
 */
export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const { can } = useAuth();
  useInvalidFormToast();
  const section = visibleSections(can).find((s) => s.tabs.some((t) => isOnTab(pathname, t.href)));

  return (
    <div className="min-h-dvh touch-manipulation [-webkit-tap-highlight-color:transparent] max-md:[&_:is(input,select,textarea)]:text-base max-lg:[&_*]:[scrollbar-width:none] max-lg:[&_*::-webkit-scrollbar]:hidden">
      <Sidebar />
      <div className="lg:pl-64 print:pl-0">
        <header className="glass-bar sticky top-0 z-20 hidden h-16 items-center justify-end gap-3 px-8 lg:flex print:hidden">
          <div className="flex items-center gap-1.5">
            <ThemeToggle />
            <UserMenu />
          </div>
        </header>
        <main className="mx-auto w-full max-w-[1280px] px-4 pt-[calc(1.25rem+env(safe-area-inset-top))] pb-[calc(6rem+env(safe-area-inset-bottom))] sm:px-6 sm:pt-8 lg:px-8 lg:py-8 print:max-w-none print:p-0">
          {section && <SectionTabs section={section} pathname={pathname} />}
          {children}
        </main>
      </div>
      <BottomNav />
    </div>
  );
}
