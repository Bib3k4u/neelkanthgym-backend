import type { ReactNode } from "react";
import { cn } from "@/lib/cn";

export type BadgeTone = "neutral" | "accent" | "success" | "danger" | "warning" | "info";

const tones: Record<BadgeTone, string> = {
  neutral: "bg-foreground/8 text-muted ring-foreground/12",
  accent: "bg-accent/15 text-accent-ink ring-accent-ink/30",
  success: "bg-success/12 text-success ring-success/30",
  danger: "bg-danger/12 text-danger ring-danger/30",
  warning: "bg-warning/14 text-warning ring-warning/30",
  info: "bg-info/12 text-info ring-info/30",
};

export function Badge({
  tone = "neutral",
  children,
  className,
}: {
  tone?: BadgeTone;
  children: ReactNode;
  className?: string;
}) {
  return (
    <span
      className={cn(
        "inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ring-1 ring-inset",
        tones[tone],
        className,
      )}
    >
      {children}
    </span>
  );
}
