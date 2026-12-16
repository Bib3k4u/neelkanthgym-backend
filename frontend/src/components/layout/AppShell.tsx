"use client";

import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import { LuMenu } from "react-icons/lu";
import { IconButton, ThemeToggle } from "@/components/ui";
import { useOnChange } from "@/hooks/useOnChange";
import { Sidebar } from "./Sidebar";
import { UserMenu } from "./UserMenu";

/** Sidebar + sticky top bar + the page content area (one max width and padding for every page). */
export function AppShell({ children }: { children: ReactNode }) {
  const [menuOpen, setMenuOpen] = useState(false);
  const pathname = usePathname();

  // Close the mobile drawer after navigating.
  useOnChange(pathname, () => setMenuOpen(false));

  return (
    <div className="min-h-dvh">
      <Sidebar open={menuOpen} onClose={() => setMenuOpen(false)} />
      <div className="lg:pl-64 print:pl-0">
        <header className="glass-bar sticky top-0 z-20 flex print:hidden h-16 items-center justify-between gap-3 px-4 sm:px-6 lg:px-8">
          <IconButton label="Open menu" onClick={() => setMenuOpen(true)} className="lg:hidden">
            <LuMenu className="size-5" />
          </IconButton>
          <div className="ml-auto flex items-center gap-1.5">
            <ThemeToggle />
            <UserMenu />
          </div>
        </header>
        <main className="mx-auto w-full max-w-[1280px] px-4 py-6 sm:px-6 sm:py-8 lg:px-8 print:max-w-none print:p-0">{children}</main>
      </div>
    </div>
  );
}
