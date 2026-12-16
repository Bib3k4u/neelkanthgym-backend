import type { ComponentProps, ReactNode } from "react";
import { cn } from "@/lib/cn";

/** The standard surface. Padding is the one spacing rule for cards: p-5, p-6 from sm up. */
export function Card({ className, ...props }: ComponentProps<"section">) {
  return <section className={cn("panel p-5 sm:p-6", className)} {...props} />;
}

export function CardHeader({
  title,
  description,
  actions,
  className,
}: {
  title: ReactNode;
  description?: ReactNode;
  actions?: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn("mb-5 flex flex-wrap items-start justify-between gap-3", className)}>
      <div className="min-w-0">
        <h2 className="text-base font-bold tracking-tight">{title}</h2>
        {description && <p className="mt-1 text-sm text-muted">{description}</p>}
      </div>
      {actions && <div className="flex shrink-0 flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}
