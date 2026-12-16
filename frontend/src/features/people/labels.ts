import type { BadgeTone } from "@/components/ui/Badge";
import type { FollowUpStatus, Gender, LeadSource, PaymentMode, PersonStage, TrialType } from "@/lib/api/types";

export const STAGE_LABEL: Record<PersonStage, string> = {
  LEAD: "Lead",
  TRIAL: "Trial",
  MEMBER: "Member",
  INACTIVE: "Inactive",
};
export const STAGE_TONE: Record<PersonStage, BadgeTone> = {
  LEAD: "info",
  TRIAL: "warning",
  MEMBER: "success",
  INACTIVE: "neutral",
};
export const ALL_STAGES: PersonStage[] = ["LEAD", "TRIAL", "MEMBER", "INACTIVE"];

export const SOURCE_LABEL: Record<LeadSource, string> = {
  WALK_IN: "Walk-in",
  REFERRAL: "Referral",
  WEBSITE_WHATSAPP: "Website / WhatsApp",
  INSTAGRAM: "Instagram",
  PARTNER: "Partner",
  OTHER: "Other",
};
export const ALL_SOURCES: LeadSource[] = ["WALK_IN", "REFERRAL", "WEBSITE_WHATSAPP", "INSTAGRAM", "PARTNER", "OTHER"];

export const FOLLOW_UP_LABEL: Record<FollowUpStatus, string> = {
  NEW: "New",
  CONTACTED: "Contacted",
  WILL_JOIN: "Will join",
  NOT_INTERESTED: "Not interested",
  JOINED: "Joined",
};
export const FOLLOW_UP_TONE: Record<FollowUpStatus, BadgeTone> = {
  NEW: "info",
  CONTACTED: "accent",
  WILL_JOIN: "success",
  NOT_INTERESTED: "neutral",
  JOINED: "success",
};
/** Statuses a person can be set to by hand ("Joined" happens when they become a member). */
export const FOLLOW_UP_CHOICES: FollowUpStatus[] = ["NEW", "CONTACTED", "WILL_JOIN", "NOT_INTERESTED"];

export const GENDER_LABEL: Record<Gender, string> = { MALE: "Male", FEMALE: "Female", OTHER: "Other" };
export const ALL_GENDERS: Gender[] = ["MALE", "FEMALE", "OTHER"];

export const TRIAL_TYPE_LABEL: Record<TrialType, string> = { FREE: "Free trial", DAY_PASS: "Day pass" };

export const PAYMENT_MODE_LABEL: Record<PaymentMode, string> = {
  CASH: "Cash",
  UPI: "UPI",
  CARD: "Card",
  BANK_TRANSFER: "Bank transfer",
  OTHER: "Other",
};
export const ALL_PAYMENT_MODES: PaymentMode[] = ["CASH", "UPI", "CARD", "BANK_TRANSFER", "OTHER"];
