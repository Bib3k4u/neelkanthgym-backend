"use client";

import Link from "next/link";
import { cn } from "@/lib/cn";
import type { VisibleSection } from "./navigation";

/**
 * The pages of one section as tabs along the top (Members | Staff | Import members, and so on).
 * Shown only on the tab pages themselves, not on a person's or a receipt's detail page.
 */
export function SectionTabs({ section, pathname }: { section: VisibleSection; pathname: string }) {
  if (section.tabs.length < 2 || !section.tabs.some((t) => t.href === pathname)) {
    return null;
  }
  return (
    <nav aria-label={`${section.label} sections`} className="-mx-4 mb-6 overflow-x-auto px-4 [scrollbar-width:none] sm:mx-0 sm:px-0 [&::-webkit-scrollbar]:hidden">
      <div role="tablist" className="flex w-max min-w-full gap-2 sm:w-auto sm:min-w-0">
        {section.tabs.map((tab) => {
          const active = tab.href === pathname;
          return (
            <Link
              key={tab.href}
              href={tab.href}
              role="tab"
              aria-selected={active}
              className={cn(
                "inline-flex h-11 shrink-0 items-center rounded-full border px-5 text-sm font-semibold whitespace-nowrap transition sm:h-10",
                active ? "border-accent-ink/60 bg-accent/15 text-accent-ink" : "border-line text-muted hover:bg-glass hover:text-foreground",
              )}
            >
              {tab.label}
            </Link>
          );
        })}
      </div>
    </nav>
  );
}
