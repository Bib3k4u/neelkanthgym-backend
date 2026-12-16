import { z } from "zod";
import { todayIso } from "@/lib/format";
import { optionalEmail, optionalHttpsUrl, optionalPhone, requiredPhone } from "@/lib/schemas";

const GENDERS = ["MALE", "FEMALE", "OTHER"] as const;
const SOURCES = ["WALK_IN", "REFERRAL", "WEBSITE_WHATSAPP", "INSTAGRAM", "PARTNER", "OTHER"] as const;

const dateOfBirth = z
  .string()
  .refine((v) => v === "" || v < todayIso(), "Date of birth must be in the past");

const followUpDate = z.string().refine((v) => v === "" || v >= todayIso(), "Choose today or a later date");

export const personSchema = z.object({
  fullName: z.string().trim().min(1, "Enter a name").max(50, "At most 50 characters"),
  phone: requiredPhone,
  email: optionalEmail,
  gender: z.enum(["", ...GENDERS]),
  dateOfBirth,
  address: z.string().trim().max(300),
  emergencyContactName: z.string().trim().max(120),
  emergencyContactPhone: optionalPhone,
  photoUrl: optionalHttpsUrl,
  locationId: z.string().min(1, "Choose a location"),
  stage: z.enum(["LEAD", "MEMBER"]),
  source: z.enum(["", ...SOURCES]),
  partnerName: z.string().trim().max(120),
  assignedTrainerId: z.string(),
  whatsappConsent: z.boolean(),
  notes: z.string().trim().max(2000),
  followUpDate,
});
export type PersonFormValues = z.infer<typeof personSchema>;
