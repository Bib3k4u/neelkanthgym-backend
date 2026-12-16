"use client";

import { useEffect, useRef, useState, type ReactNode } from "react";
import { LuX } from "react-icons/lu";
import { useOnChange } from "@/hooks/useOnChange";
import { cn } from "@/lib/cn";

const widths = { sm: "sm:max-w-md", md: "sm:max-w-xl", lg: "sm:max-w-3xl" } as const;

/** How long the slide-down takes before the dialog is really closed (phones only). */
const LEAVE_MS = 240;

/**
 * Accessible dialog built on the native <dialog> element: focus is trapped, Escape closes it and
 * the page behind is inert. Header and footer stay put while the body scrolls.
 * On a phone it is a full-width sheet that slides up from the bottom (and back down), on larger
 * screens a centred card.
 */
export function Modal({
  open,
  onClose,
  title,
  description,
  children,
  footer,
  size = "md",
}: {
  open: boolean;
  onClose: () => void;
  title: string;
  description?: string;
  children: ReactNode;
  footer?: ReactNode;
  size?: keyof typeof widths;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const [leaving, setLeaving] = useState(false);
  useOnChange(open, () => setLeaving(false));

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) {
      return;
    }
    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  /** The person asked to close it: on a phone let the sheet slide down first. */
  const requestClose = () => {
    if (leaving) {
      return;
    }
    const sheet = window.matchMedia("(max-width: 639px) and (prefers-reduced-motion: no-preference)").matches;
    if (!sheet) {
      onClose();
      return;
    }
    setLeaving(true);
    window.setTimeout(onClose, LEAVE_MS);
  };

  return (
    <dialog
      ref={ref}
      onClose={onClose}
      onCancel={(e) => {
        e.preventDefault();
        requestClose();
      }}
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          requestClose();
        }
      }}
      className={cn(
        // phone: full-width sheet pinned to the bottom, nearly full height
        "m-0 mt-auto h-auto max-h-[calc(100dvh-env(safe-area-inset-top)-0.75rem)] w-full max-w-none flex-col overflow-hidden rounded-t-[1.75rem] rounded-b-none border-x-0 border-t border-b-0 border-line bg-elevated p-0 text-foreground shadow-pop open:flex",
        "backdrop:bg-black/60 backdrop:backdrop-blur-sm",
        "transition-transform duration-300 ease-[cubic-bezier(0.32,0.72,0,1)] starting:translate-y-full",
        leaving && "translate-y-full duration-[240ms] ease-in",
        // larger screens: centred card
        "sm:m-auto sm:max-h-[calc(100dvh-2rem)] sm:w-[calc(100%-2rem)] sm:rounded-2xl sm:border sm:starting:translate-y-0",
        widths[size],
      )}
    >
      {open && (
        <>
          <span aria-hidden className="mx-auto mt-2.5 -mb-1 h-1.5 w-11 shrink-0 rounded-full bg-foreground/20 sm:hidden" />
          <header className="flex items-start justify-between gap-4 border-b border-line px-5 pt-3 pb-4 sm:px-6 sm:pt-4">
            <div className="min-w-0 pt-1">
              <h2 className="text-xl font-bold tracking-tight sm:text-lg">{title}</h2>
              {description && <p className="mt-1 text-sm text-muted">{description}</p>}
            </div>
            <button
              type="button"
              aria-label="Close"
              onClick={requestClose}
              className="grid size-10 shrink-0 place-items-center rounded-full bg-foreground/10 text-foreground transition hover:bg-foreground/15 active:scale-95 sm:-mr-2 sm:size-9 sm:bg-transparent"
            >
              <LuX className="size-5" />
            </button>
          </header>
          <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain px-5 py-5 sm:px-6">{children}</div>
          {footer && (
            <footer className="flex flex-wrap items-center justify-end gap-3 border-t border-line px-5 pt-4 pb-[max(1rem,env(safe-area-inset-bottom))] sm:px-6 sm:pb-4 [&>*]:flex-1 sm:[&>*]:flex-none">
              {footer}
            </footer>
          )}
        </>
      )}
    </dialog>
  );
}
