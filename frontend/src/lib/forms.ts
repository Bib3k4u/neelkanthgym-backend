import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { errorMessage, isApiError } from "@/lib/api/errors";

/** Trims text and turns blank optional fields into undefined so the API never gets "". */
export function clean<T extends object>(values: T): T {
  const out: Record<string, unknown> = {};
  for (const [key, value] of Object.entries(values)) {
    if (typeof value === "string") {
      const trimmed = value.trim();
      out[key] = trimmed === "" ? undefined : trimmed;
    } else {
      out[key] = value;
    }
  }
  return out as T;
}

/**
 * Puts the server's per-field validation messages onto the matching inputs.
 * Returns a message for the form banner when the error is not about a single field.
 */
export function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly Path<T>[],
  /** For forms whose inputs are named differently from the API (e.g. rupees on screen, `amountPaise` in the API). */
  aliases: Record<string, Path<T>> = {},
): string | null {
  if (isApiError(error) && error.fieldErrors.length > 0) {
    let unmapped = false;
    for (const fe of error.fieldErrors) {
      const field = aliases[fe.field] ?? fields.find((f) => f === fe.field);
      if (field) {
        setError(field, { type: "server", message: fe.message });
      } else {
        unmapped = true;
      }
    }
    return unmapped ? error.message : null;
  }
  return errorMessage(error);
}
