import { z } from "zod";
import { optionalEmail, requiredPhone } from "@/lib/schemas";

export const ROLE_VALUES = ["SUPER_ADMIN", "LOCATION_ADMIN", "TRAINER"] as const;

const phone = requiredPhone;

export const username = z
  .string()
  .trim()
  .regex(/^[A-Za-z0-9._-]{3,32}$/, "3-32 characters: letters, digits, dot, dash, underscore");


/** Rules that depend on several fields, shared by the create and access forms. */
export function accessRules(
  value: { roles: string[]; locationIds: string[]; loginEnabled: boolean },
  ctx: z.RefinementCtx,
  hasEmail: boolean,
) {
  if (!value.roles.includes("SUPER_ADMIN") && value.locationIds.length === 0) {
    ctx.addIssue({ code: "custom", path: ["locationIds"], message: "Choose at least one location" });
  }
  if (value.loginEnabled && !hasEmail) {
    ctx.addIssue({ code: "custom", path: ["loginEnabled"], message: "Add an email first: it is the Google account used to sign in" });
  }
}

export const createStaffSchema = z
  .object({
    username,
    phone,
    email: optionalEmail,
    fullName: z.string().trim().max(120),
    roles: z.array(z.enum(ROLE_VALUES)).min(1, "Choose at least one role"),
    locationIds: z.array(z.string()),
    loginEnabled: z.boolean(),
  })
  .superRefine((v, ctx) => accessRules(v, ctx, v.email !== ""));
export type CreateStaffValues = z.infer<typeof createStaffSchema>;

export const staffProfileSchema = z.object({
  username,
  phone,
  email: optionalEmail,
  fullName: z.string().trim().max(120),
  bio: z.string().trim().max(1000),
  photoUrl: z.string().trim().refine((v) => v === "" || v.startsWith("https://"), "Must start with https://"),
});
export type StaffProfileValues = z.infer<typeof staffProfileSchema>;
