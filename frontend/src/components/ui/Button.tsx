import Link from "next/link";
import type { ComponentProps, ReactNode } from "react";
import { LuLoaderCircle } from "react-icons/lu";
import { cn } from "@/lib/cn";

export type ButtonVariant = "primary" | "secondary" | "ghost" | "danger" | "dangerSoft";
export type ButtonSize = "sm" | "md";

const base =
  "inline-flex shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-full font-semibold transition duration-200 focus-visible:outline-offset-2 disabled:pointer-events-none disabled:opacity-50";

const variants: Record<ButtonVariant, string> = {
  primary: "bg-accent text-ink shadow-[0_8px_24px_-12px_var(--accent)] hover:brightness-105 active:brightness-95",
  secondary: "border border-line bg-glass text-foreground hover:border-foreground/30 hover:bg-glass-strong",
  ghost: "text-muted hover:bg-glass hover:text-foreground",
  danger: "bg-danger text-on-danger hover:brightness-110 active:brightness-95",
  dangerSoft: "border border-danger/40 text-danger hover:bg-danger/10",
};

const sizes: Record<ButtonSize, string> = {
  sm: "h-9 px-4 text-sm",
  md: "h-11 px-6 text-sm",
};

export function buttonStyles(variant: ButtonVariant = "primary", size: ButtonSize = "md", className?: string) {
  return cn(base, variants[variant], sizes[size], className);
}

interface CommonProps {
  variant?: ButtonVariant;
  size?: ButtonSize;
  icon?: ReactNode;
}

export function Button({
  variant,
  size,
  icon,
  loading = false,
  children,
  className,
  disabled,
  type = "button",
  ...props
}: CommonProps & ComponentProps<"button"> & { loading?: boolean }) {
  return (
    <button
      type={type}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      className={buttonStyles(variant, size, className)}
      {...props}
    >
      {loading ? <LuLoaderCircle className="size-4 animate-spin" aria-hidden /> : icon}
      {children}
    </button>
  );
}

export function ButtonLink({
  variant,
  size,
  icon,
  children,
  className,
  ...props
}: CommonProps & ComponentProps<typeof Link>) {
  return (
    <Link className={buttonStyles(variant, size, className)} {...props}>
      {icon}
      {children}
    </Link>
  );
}

/** Icon-only button. A label is required so it is usable with a screen reader. */
export function IconButton({
  label,
  children,
  className,
  type = "button",
  ...props
}: { label: string } & ComponentProps<"button">) {
  return (
    <button
      type={type}
      aria-label={label}
      title={label}
      className={cn(
        "inline-flex size-9 shrink-0 items-center justify-center rounded-full text-muted transition hover:bg-glass hover:text-foreground disabled:pointer-events-none disabled:opacity-50",
        className,
      )}
      {...props}
    >
      {children}
    </button>
  );
}
