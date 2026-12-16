import type { ReactNode } from "react";
import { LuLoaderCircle, LuTriangleAlert } from "react-icons/lu";
import { cn } from "@/lib/cn";
import { Button } from "./Button";

export function Spinner({ className }: { className?: string }) {
  return <LuLoaderCircle className={cn("size-5 animate-spin text-muted", className)} aria-label="Loading" role="status" />;
}

export function Skeleton({ className }: { className?: string }) {
  return (
    <div
      aria-hidden
      className={cn(
        "animate-[shimmer_1.6s_linear_infinite] rounded-lg bg-[linear-gradient(90deg,transparent,var(--glass-strong),transparent)] bg-[length:200%_100%] bg-foreground/6",
        className,
      )}
    />
  );
}

/** Placeholder rows while a list loads. */
export function ListSkeleton({ rows = 5 }: { rows?: number }) {
  return (
    <div className="space-y-3" aria-busy>
      {Array.from({ length: rows }, (_, i) => (
        <Skeleton key={i} className="h-12 w-full" />
      ))}
    </div>
  );
}

export function EmptyState({
  icon,
  title,
  description,
  action,
}: {
  icon: ReactNode;
  title: string;
  description?: string;
  action?: ReactNode;
}) {
  return (
    <div className="flex flex-col items-center px-4 py-12 text-center">
      <div className="mb-4 flex size-12 items-center justify-center rounded-full bg-accent/15 text-accent-ink [&>svg]:size-6">
        {icon}
      </div>
      <h3 className="text-base font-bold">{title}</h3>
      {description && <p className="mt-1 max-w-sm text-sm text-muted">{description}</p>}
      {action && <div className="mt-5">{action}</div>}
    </div>
  );
}

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div role="alert" className="flex flex-col items-center px-4 py-12 text-center">
      <div className="mb-4 flex size-12 items-center justify-center rounded-full bg-danger/12 text-danger">
        <LuTriangleAlert className="size-6" />
      </div>
      <h3 className="text-base font-bold">We could not load this</h3>
      <p className="mt-1 max-w-sm text-sm text-muted">{message}</p>
      {onRetry && (
        <Button variant="secondary" size="sm" className="mt-5" onClick={onRetry}>
          Try again
        </Button>
      )}
    </div>
  );
}

/** Inline form-level error banner. */
export function FormError({ message, className }: { message?: string | null; className?: string }) {
  if (!message) {
    return null;
  }
  return (
    <p role="alert" className={cn("rounded-xl border border-danger/40 bg-danger/10 px-3.5 py-2.5 text-sm font-medium text-danger", className)}>
      {message}
    </p>
  );
}
