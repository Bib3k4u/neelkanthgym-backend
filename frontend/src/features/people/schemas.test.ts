import { describe, expect, it } from "vitest";
import { personSchema } from "./schemas";

const valid = {
  fullName: "Rahul Sharma",
  phone: "+919810011111",
  email: "",
  gender: "",
  dateOfBirth: "",
  address: "",
  emergencyContactName: "",
  emergencyContactPhone: "",
  photoUrl: "",
  locationId: "loc-1",
  stage: "LEAD",
  source: "",
  partnerName: "",
  assignedTrainerId: "",
  whatsappConsent: false,
  notes: "",
  followUpDate: "",
} as const;

const issues = (value: object) => {
  const result = personSchema.safeParse(value);
  return result.success ? [] : result.error.issues.map((i) => `${String(i.path[0])}: ${i.message}`);
};

describe("personSchema", () => {
  it("accepts a person with only name, phone and location", () => {
    expect(issues(valid)).toEqual([]);
  });

  it("requires name, phone and location", () => {
    expect(issues({ ...valid, fullName: " ", phone: "", locationId: "" })).toEqual([
      "fullName: Enter a name",
      "phone: Enter a phone number",
      "locationId: Choose a location",
    ]);
  });

  it("rejects a short Indian number, a bad email, an http photo link and a future birth date", () => {
    const result = issues({ ...valid, phone: "+9112345", email: "nope", photoUrl: "http://x.com/a.png", dateOfBirth: "2999-01-01" });
    expect(result).toContain("phone: Enter a 10-digit Indian mobile number");
    expect(result).toContain("email: Enter a valid email");
    expect(result).toContain("photoUrl: Must start with https://");
    expect(result).toContain("dateOfBirth: Date of birth must be in the past");
  });

  it("does not allow a follow-up date in the past", () => {
    expect(issues({ ...valid, followUpDate: "2000-01-01" })).toEqual(["followUpDate: Choose today or a later date"]);
  });
});
