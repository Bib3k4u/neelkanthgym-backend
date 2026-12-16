"use client";

import type { CountryCode } from "libphonenumber-js";
import { useEffect, useId, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { LuCheck, LuChevronDown, LuSearch } from "react-icons/lu";
import { cn } from "@/lib/cn";
import { sanitizePhoneDigits } from "@/lib/inputs";
import { dialCountries, dialCodeOf, examplePlaceholder, joinE164, splitE164, type DialCountry } from "@/lib/phone";
import { controlStyles, describedBy, FieldFrame, type FieldFrameProps } from "./fields";

/**
 * Phone number box with a country-code picker (India by default).
 * The value is always an E.164 string ("+919810642646") or "" when empty, which is what the API stores.
 */
export function PhoneField({
  label,
  hint,
  error,
  required,
  className,
  value,
  onChange,
  onBlur,
  name,
  disabled,
}: FieldFrameProps & {
  value: string;
  onChange: (e164: string) => void;
  onBlur?: () => void;
  name?: string;
  disabled?: boolean;
}) {
  const id = useId();
  const [country, setCountry] = useState<CountryCode>(() => splitE164(value).country);
  const [national, setNational] = useState(() => splitE164(value).national);
  // The last value this box knows about. When the form hands us a different one (reset, a saved
  // record loading), start over from it; that also puts the country back to India for an empty value.
  const [known, setKnown] = useState(value);

  if (value !== known) {
    const next = splitE164(value);
    setKnown(value);
    setCountry(next.country);
    setNational(next.national);
  }

  const update = (nextCountry: CountryCode, nextNational: string) => {
    const next = joinE164(nextCountry, nextNational);
    setCountry(nextCountry);
    setNational(nextNational);
    setKnown(next);
    onChange(next);
  };

  return (
    <FieldFrame id={id} {...{ label, hint, error, required, className }}>
      <div className="flex gap-2">
        <CountryPicker country={country} onPick={(c) => update(c, national)} disabled={disabled} label={`${label} country code`} />
        <input
          id={id}
          name={name}
          type="tel"
          inputMode="tel"
          autoComplete="off"
          disabled={disabled}
          value={national}
          placeholder={examplePlaceholder(country)}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy(id, error, hint)}
          onChange={(e) => update(country, sanitizePhoneDigits(e.target.value, dialCodeOf(country)))}
          onBlur={onBlur}
          className={cn(controlStyles, "h-11 min-w-0 flex-1")}
        />
      </div>
    </FieldFrame>
  );
}

const PANEL_WIDTH = 288;
const PANEL_HEIGHT = 320;

function CountryPicker({
  country,
  onPick,
  disabled,
  label,
}: {
  country: CountryCode;
  onPick: (country: CountryCode) => void;
  disabled?: boolean;
  label: string;
}) {
  const button = useRef<HTMLButtonElement>(null);
  const panel = useRef<HTMLDivElement>(null);
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const [position, setPosition] = useState<{ top: number; left: number; container: Element } | null>(null);

  const countries = useMemo(() => dialCountries(), []);
  const results = useMemo(() => {
    const q = query.trim().toLowerCase().replace(/^\+/, "");
    return q
      ? countries.filter((c) => c.name.toLowerCase().includes(q) || c.iso.toLowerCase() === q || c.dialCode.startsWith(q))
      : countries;
  }, [countries, query]);

  const show = () => {
    const rect = button.current?.getBoundingClientRect();
    if (!rect) {
      return;
    }
    // Fixed positioning keeps the list from being clipped by a scrolling modal body.
    const below = window.innerHeight - rect.bottom;
    const top = below >= PANEL_HEIGHT + 16 ? rect.bottom + 8 : Math.max(8, rect.top - PANEL_HEIGHT - 8);
    // Inside the modal when there is one: a modal dialog sits in the top layer and everything outside it is inert.
    const container = button.current?.closest("dialog") ?? document.body;
    setPosition({ top, left: Math.min(rect.left, window.innerWidth - PANEL_WIDTH - 8), container });
    setQuery("");
    setOpen(true);
  };

  const close = (refocus: boolean) => {
    setOpen(false);
    if (refocus) {
      button.current?.focus();
    }
  };

  const pick = (c: DialCountry) => {
    onPick(c.iso);
    close(true);
  };

  useEffect(() => {
    if (!open) {
      return;
    }
    const onPointerDown = (e: PointerEvent) => {
      const target = e.target as Node;
      if (!panel.current?.contains(target) && !button.current?.contains(target)) {
        setOpen(false);
      }
    };
    const dismiss = () => setOpen(false);
    document.addEventListener("pointerdown", onPointerDown);
    window.addEventListener("resize", dismiss);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      window.removeEventListener("resize", dismiss);
    };
  }, [open]);

  return (
    <>
      <button
        ref={button}
        type="button"
        disabled={disabled}
        aria-label={label}
        aria-haspopup="listbox"
        aria-expanded={open}
        onClick={() => (open ? close(false) : show())}
        className={cn(controlStyles, "inline-flex h-11 w-auto shrink-0 cursor-pointer items-center gap-1.5 px-3 font-semibold")}
      >
        <span className="text-xs text-muted">{country}</span>
        <span>+{dialCodeOf(country)}</span>
        <LuChevronDown aria-hidden className={cn("size-4 text-muted transition", open && "rotate-180")} />
      </button>

      {open &&
        position &&
        createPortal(
          <div
            ref={panel}
            role="presentation"
            style={{ top: position.top, left: position.left, width: PANEL_WIDTH, maxHeight: PANEL_HEIGHT }}
            onKeyDown={(e) => {
              if (e.key === "Escape") {
                e.preventDefault();
                e.stopPropagation();
                close(true);
              }
            }}
            className="fixed z-[100] flex flex-col overflow-hidden rounded-xl border border-line bg-elevated shadow-pop"
          >
            <div className="relative border-b border-line p-2">
              <LuSearch aria-hidden className="pointer-events-none absolute top-1/2 left-5 size-4 -translate-y-1/2 text-muted" />
              <input
                autoFocus
                type="text"
                value={query}
                placeholder="Search country or code"
                aria-label="Search country or code"
                onChange={(e) => setQuery(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === "Enter") {
                    e.preventDefault();
                    const first = results[0];
                    if (first) {
                      pick(first);
                    }
                  }
                }}
                className={cn(controlStyles, "h-10 pl-9")}
              />
            </div>
            <ul role="listbox" aria-label="Countries" className="overflow-y-auto p-1.5">
              {results.length === 0 && <li className="px-3 py-6 text-center text-sm text-muted">No country found</li>}
              {results.map((c) => (
                <li key={c.iso} role="option" aria-selected={c.iso === country}>
                  <button
                    type="button"
                    onClick={() => pick(c)}
                    className={cn(
                      "flex w-full items-center gap-3 rounded-lg px-3 py-2 text-left text-sm transition hover:bg-foreground/[0.06] focus-visible:bg-foreground/[0.06] focus-visible:outline-none",
                      c.iso === country && "bg-accent/10",
                    )}
                  >
                    <span className="w-6 shrink-0 text-xs font-semibold text-muted">{c.iso}</span>
                    <span className="min-w-0 flex-1 truncate">{c.name}</span>
                    <span className="shrink-0 text-muted">+{c.dialCode}</span>
                    {c.iso === country && <LuCheck aria-hidden className="size-4 shrink-0 text-accent-ink" />}
                  </button>
                </li>
              ))}
            </ul>
          </div>,
          position.container,
        )}
    </>
  );
}

