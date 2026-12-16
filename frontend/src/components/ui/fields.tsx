"use client";

import { useId, type ComponentProps, type ReactNode } from "react";
import { LuChevronDown } from "react-icons/lu";
import { cn } from "@/lib/cn";
import { sanitizeMoney } from "@/lib/inputs";

/** Shared control styling so every input, select and textarea looks and sizes the same. */
export const controlStyles =
  "w-full min-w-0 max-w-full rounded-xl border border-line bg-surface px-3.5 text-sm text-foreground transition placeholder:text-muted/70 focus:border-accent-ink focus:outline-none focus-visible:outline-none disabled:opacity-60 aria-[invalid=true]:border-danger";

export interface FieldFrameProps {
  label: string;
  hint?: ReactNode;
  error?: string;
  required?: boolean;
  className?: string;
}

export function FieldFrame({
  id,
  label,
  hint,
  error,
  required,
  className,
  children,
}: FieldFrameProps & { id: string; children: ReactNode }) {
  return (
    <div className={cn("flex flex-col gap-1.5", className)}>
      <label htmlFor={id} className="text-sm font-semibold">
        {label}
        {required && (
          <span className="ml-0.5 text-danger" aria-hidden>
            *
          </span>
        )}
      </label>
      {children}
      {error ? (
        <p id={`${id}-msg`} role="alert" className="text-xs font-medium text-danger">
          {error}
        </p>
      ) : (
        hint && (
          <p id={`${id}-msg`} className="text-xs text-muted">
            {hint}
          </p>
        )
      )}
    </div>
  );
}

export function describedBy(id: string, error?: string, hint?: ReactNode) {
  return error || hint ? `${id}-msg` : undefined;
}

export function TextField({
  label,
  hint,
  error,
  required,
  className,
  inputClassName,
  prefix,
  ...props
}: FieldFrameProps & { inputClassName?: string; prefix?: string } & Omit<ComponentProps<"input">, "prefix">) {
  const id = useId();
  return (
    <FieldFrame id={id} {...{ label, hint, error, required, className }}>
      <div className="relative">
        {prefix && (
          <span
            aria-hidden
            className="pointer-events-none absolute inset-y-0 left-3.5 flex items-center text-sm font-semibold text-muted"
          >
            {prefix}
          </span>
        )}
        <input
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy(id, error, hint)}
          required={required}
          className={cn(controlStyles, "h-11", prefix && "pl-8", inputClassName)}
          {...props}
        />
      </div>
    </FieldFrame>
  );
}

export function TextareaField({
  label,
  hint,
  error,
  required,
  className,
  ...props
}: FieldFrameProps & ComponentProps<"textarea">) {
  const id = useId();
  return (
    <FieldFrame id={id} {...{ label, hint, error, required, className }}>
      <textarea
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, error, hint)}
        rows={3}
        className={cn(controlStyles, "min-h-24 resize-y py-2.5")}
        {...props}
      />
    </FieldFrame>
  );
}

/** A native select with our own chevron, so the arrow sits inside the box instead of at the browser's far edge. */
function SelectControl({ className, children, ...props }: ComponentProps<"select">) {
  return (
    <div className="relative">
      <select className={cn(controlStyles, "h-11 cursor-pointer appearance-none pr-10", className)} {...props}>
        {children}
      </select>
      <LuChevronDown aria-hidden className="pointer-events-none absolute top-1/2 right-3.5 size-4 -translate-y-1/2 text-muted" />
    </div>
  );
}

export function SelectField({
  label,
  hint,
  error,
  required,
  className,
  children,
  ...props
}: FieldFrameProps & ComponentProps<"select">) {
  const id = useId();
  return (
    <FieldFrame id={id} {...{ label, hint, error, required, className }}>
      <SelectControl id={id} aria-invalid={error ? true : undefined} aria-describedby={describedBy(id, error, hint)} {...props}>
        {children}
      </SelectControl>
    </FieldFrame>
  );
}

/** A compact select with no label, for filter bars. */
export function FilterSelect({ className, children, ...props }: ComponentProps<"select">) {
  return (
    <div className={cn("relative", className)}>
      <select className={cn(controlStyles, "h-10 cursor-pointer appearance-none pr-9")} {...props}>
        {children}
      </select>
      <LuChevronDown aria-hidden className="pointer-events-none absolute top-1/2 right-3 size-4 -translate-y-1/2 text-muted" />
    </div>
  );
}

/** A compact date box with no label, for filter bars. */
export function FilterDate({ className, ...props }: Omit<ComponentProps<"input">, "type">) {
  return <input type="date" className={cn(controlStyles, "h-10 w-full min-w-0 cursor-pointer sm:w-auto sm:min-w-[9.5rem]", className)} {...props} />;
}

/** Money box in rupees. The caller converts to paise with rupeesToPaise(). */
export function MoneyField({ label, onChange, onFocus, ...props }: Omit<ComponentProps<typeof TextField>, "type" | "inputMode">) {
  return (
    <TextField
      label={label}
      inputMode="decimal"
      autoComplete="off"
      placeholder="0"
      prefix="₹"
      {...props}
      onChange={(event) => {
        event.target.value = sanitizeMoney(event.target.value);
        onChange?.(event);
      }}
      // Select what is there, so typing replaces "0" instead of becoming "0200".
      onFocus={(event) => {
        event.target.select();
        onFocus?.(event);
      }}
    />
  );
}

export function Switch({
  checked,
  onChange,
  label,
  description,
  disabled,
}: {
  checked: boolean;
  onChange: (next: boolean) => void;
  label: string;
  description?: ReactNode;
  disabled?: boolean;
}) {
  const id = useId();
  return (
    <div className="flex items-start justify-between gap-4">
      <div className="min-w-0">
        <label htmlFor={id} className="text-sm font-semibold">
          {label}
        </label>
        {description && <p className="mt-0.5 text-xs text-muted">{description}</p>}
      </div>
      <button
        id={id}
        type="button"
        role="switch"
        aria-checked={checked}
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={cn(
          "relative mt-0.5 h-6 w-11 shrink-0 rounded-full border border-line transition disabled:opacity-50",
          checked ? "bg-accent" : "bg-foreground/12",
        )}
      >
        <span
          className={cn(
            "absolute top-0.5 left-0.5 size-5 rounded-full bg-white shadow transition-transform",
            checked ? "translate-x-5" : "translate-x-0",
          )}
        />
      </button>
    </div>
  );
}

/** A checkbox rendered as a selectable row, used for roles and locations. */
export function CheckRow({
  checked,
  onChange,
  title,
  description,
  disabled,
  type = "checkbox",
}: {
  checked: boolean;
  onChange: (next: boolean) => void;
  title: string;
  description?: ReactNode;
  disabled?: boolean;
  type?: "checkbox" | "radio";
}) {
  return (
    <label
      className={cn(
        "flex cursor-pointer items-start gap-3 rounded-xl border p-3.5 transition has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-accent-ink",
        checked ? "border-accent-ink/60 bg-accent/10" : "border-line hover:bg-glass",
        disabled && "cursor-not-allowed opacity-60",
      )}
    >
      <input
        type={type}
        checked={checked}
        disabled={disabled}
        onChange={(e) => onChange(e.target.checked)}
        className="mt-0.5 size-4 shrink-0 accent-[var(--accent-ink)]"
      />
      <span className="min-w-0">
        <span className="block text-sm font-semibold">{title}</span>
        {description && <span className="mt-0.5 block text-xs text-muted">{description}</span>}
      </span>
    </label>
  );
}
