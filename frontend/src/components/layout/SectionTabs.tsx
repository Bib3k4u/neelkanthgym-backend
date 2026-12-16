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
    <nav aria-label={`${section.label} sections`} className="sticky top-0 z-20 -mx-4 mb-4 -mt-5 overflow-x-auto sm:-mt-8 bg-background/85 px-4 pt-[max(0.75rem,env(safe-area-inset-top))] pb-3 backdrop-blur-xl [scrollbar-width:none] sm:-mx-6 sm:px-6 lg:static lg:mx-0 lg:mt-0 lg:mb-6 lg:bg-transparent lg:p-0 lg:backdrop-blur-none [&::-webkit-scrollbar]:hidden">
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
