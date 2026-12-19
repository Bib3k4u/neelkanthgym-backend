"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { LuCircleAlert, LuCircleCheck, LuX } from "react-icons/lu";
import { cn } from "@/lib/cn";

type ToastTone = "success" | "error";
interface ToastItem {
  id: number;
  tone: ToastTone;
  message: string;
}

interface ToastApi {
  success: (message: string) => void;
  error: (message: string) => void;
}

const ToastContext = createContext<ToastApi | null>(null);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<ToastItem[]>([]);
  const nextId = useRef(1);
  const layer = useRef<HTMLDivElement>(null);

  const dismiss = useCallback((id: number) => setItems((list) => list.filter((t) => t.id !== id)), []);

  const push = useCallback(
    (tone: ToastTone, message: string) => {
      const id = nextId.current++;
      // The same message twice in a row (a repeated failed save) replaces the first instead of stacking.
      setItems((list) => [...list.filter((t) => t.message !== message).slice(-3), { id, tone, message }]);
      setTimeout(() => dismiss(id), tone === "error" ? 7000 : 4000);
    },
    [dismiss],
  );

  const api = useMemo<ToastApi>(
    () => ({ success: (m) => push("success", m), error: (m) => push("error", m) }),
    [push],
  );

  // Dialogs open in the browser's top layer, which z-index cannot beat. Showing the toasts as a popover
  // puts them in the top layer too, and re-showing it on every change keeps them above any open dialog.
  useEffect(() => {
    const el = layer.current;
    if (!el || typeof el.showPopover !== "function") {
      return;
    }
    if (el.matches(":popover-open")) {
      el.hidePopover();
    }
    if (items.length > 0) {
      el.showPopover();
    }
  }, [items]);

  return (
    <ToastContext.Provider value={api}>
      {children}
      <div
        ref={layer}
        popover="manual"
        aria-live="polite"
        className="pointer-events-none fixed inset-x-4 top-auto bottom-[calc(5.5rem+env(safe-area-inset-bottom))] z-[100] m-0 h-auto w-auto flex-col items-center gap-2 overflow-visible border-0 bg-transparent p-0 text-foreground not-popover-open:hidden popover-open:flex sm:inset-x-auto sm:right-6 sm:items-end lg:bottom-6"
      >
        {items.map((t) => (
          <div
            key={t.id}
            role={t.tone === "error" ? "alert" : "status"}
            className="panel pointer-events-auto flex w-full max-w-sm animate-[toast-in_0.25s_ease-out] items-start gap-3 p-4 sm:w-96"
          >
            {t.tone === "success" ? (
              <LuCircleCheck className={cn("mt-0.5 size-5 text-success")} aria-hidden />
            ) : (
              <LuCircleAlert className="mt-0.5 size-5 text-danger" aria-hidden />
            )}
            <p className="flex-1 text-sm font-medium">{t.message}</p>
            <button
              type="button"
              aria-label="Dismiss"
              onClick={() => dismiss(t.id)}
              className="text-muted transition hover:text-foreground"
            >
              <LuX className="size-4" />
            </button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast(): ToastApi {
  const ctx = useContext(ToastContext);
  if (!ctx) {
    throw new Error("useToast must be used inside <ToastProvider>");
  }
  return ctx;
}
