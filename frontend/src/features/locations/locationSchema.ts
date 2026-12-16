import { z } from "zod";
import { optionalEmail, optionalHttpsUrl, optionalPhone } from "@/lib/schemas";
import type { Location } from "@/lib/api/types";

export const locationSchema = z
  .object({
    name: z.string().trim().min(1, "Enter a name").max(120),
    code: z.string().trim().regex(/^[A-Za-z0-9]{2,8}$/, "2-8 letters or digits"),
    addressLine: z.string().trim().min(1, "Enter the address").max(300),
    country: z.string().trim().min(1, "Choose a country"),
    state: z.string().trim().max(80),
    city: z.string().trim().max(80),
    pincode: z.string().trim().max(10),
    phone: optionalPhone,
    whatsappNumber: optionalPhone,
    email: optionalEmail,
    mapLink: optionalHttpsUrl,
  })
  .superRefine((v, ctx) => {
    if (v.pincode === "") {
      return;
    }
    if (v.country === "India" ? !/^\d{6}$/.test(v.pincode) : !/^[A-Za-z0-9][A-Za-z0-9 -]{1,8}[A-Za-z0-9]$/.test(v.pincode)) {
      ctx.addIssue({ code: "custom", path: ["pincode"], message: v.country === "India" ? "Pincode is 6 digits" : "Enter a valid postal code" });
    }
  });

export type LocationValues = z.infer<typeof locationSchema>;

export const LOCATION_FIELDS = ["name", "code", "addressLine", "country", "state", "city", "pincode", "phone", "whatsappNumber", "email", "mapLink"] as const;

export function locationDefaults(location?: Location): LocationValues {
  return {
    name: location?.name ?? "",
    code: location?.code ?? "",
    addressLine: location?.addressLine ?? "",
    country: location?.country ?? "India",
    state: location?.state ?? "",
    city: location?.city ?? "",
    pincode: location?.pincode ?? "",
    phone: location?.phone ?? "",
    whatsappNumber: location?.whatsappNumber ?? "",
    email: location?.email ?? "",
    mapLink: location?.mapLink ?? "",
  };
}
