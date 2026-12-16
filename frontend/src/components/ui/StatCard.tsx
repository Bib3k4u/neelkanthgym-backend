import Link from "next/link";
import type { ReactNode } from "react";
import { cn } from "@/lib/cn";
import { Card } from "./Card";
import { Skeleton } from "./states";

/** A single headline number. Becomes a link when {@code href} is given. */
export function StatCard({
  label,
  value,
  hint,
  icon,
  href,
  loading,
}: {
  label: string;
  value: ReactNode;
  hint?: string;
  icon: ReactNode;
  href?: string;
  loading?: boolean;
}) {
  const body = (
    <Card
      className={cn(
        "h-full p-4 sm:p-6",
        href && "transition hover:border-accent/50",
      )}
    >
      <div className="flex items-start justify-between gap-3">
        <p className="text-[11px] leading-4 font-semibold tracking-wider text-muted uppercase sm:text-xs">
          {label}
        </p>
        <span className="hidden size-9 shrink-0 items-center justify-center rounded-full bg-accent/15 text-accent-ink sm:flex [&>svg]:size-[18px]">
          {icon}
        </span>
      </div>
      {loading ? (
        <Skeleton className="mt-3 h-9 w-20" />
      ) : (
        <p className="mt-2 font-heading text-3xl leading-none font-semibold sm:mt-3 sm:text-4xl">
          {value}
        </p>
      )}
      {hint && (
        <p className="mt-1.5 text-xs text-muted sm:mt-2 sm:text-sm">{hint}</p>
      )}
    </Card>
  );
  return href ? (
    <Link
      href={href}
      className="block rounded-[inherit] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent"
    >
      {body}
    </Link>
  ) : (
    body
  );
}
