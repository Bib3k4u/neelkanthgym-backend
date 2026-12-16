import { z } from "zod";
import { phoneError } from "./phone";

/** Shared zod pieces so every form validates the same way. */

export const requiredPhone = z
  .string()
  .trim()
  .min(1, "Enter a phone number")
  .superRefine((value, ctx) => {
    const message = phoneError(value);
    if (message) {
      ctx.addIssue({ code: "custom", message });
    }
  });

export const optionalPhone = z
  .string()
  .trim()
  .superRefine((value, ctx) => {
    const message = phoneError(value);
    if (message) {
      ctx.addIssue({ code: "custom", message });
    }
  });

export const optionalEmail = z
  .string()
  .trim()
  .refine((v) => v === "" || /^\S+@\S+\.\S+$/.test(v), "Enter a valid email");

export const optionalHttpsUrl = z
  .string()
  .trim()
  .refine((v) => v === "" || v.startsWith("https://"), "Must start with https://");
