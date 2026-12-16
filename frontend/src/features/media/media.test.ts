import { describe, expect, it } from "vitest";
import { imageProblem, isMediaNotConfigured } from "@/lib/api/media";
import { ApiError } from "@/lib/api/errors";

const file = (over: Partial<{ name: string; type: string; size: number }> = {}) => ({ name: "a.jpg", type: "image/jpeg", size: 1000, ...over });

describe("imageProblem", () => {
  it("accepts jpg, png and webp under the limit", () => {
    for (const type of ["image/jpeg", "image/png", "image/webp"]) {
      expect(imageProblem(file({ type }))).toBeNull();
    }
  });

  it("rejects other types, empty files and oversized files with the file name", () => {
    expect(imageProblem(file({ name: "x.gif", type: "image/gif" }))).toContain("x.gif");
    expect(imageProblem(file({ type: "application/pdf" }))).toMatch(/JPG, PNG or WebP/);
    expect(imageProblem(file({ size: 0 }))).toMatch(/empty/);
    expect(imageProblem(file({ size: 11 * 1024 * 1024 }))).toMatch(/10 MB/);
    expect(imageProblem(file({ size: 10 * 1024 * 1024 }))).toBeNull();
  });
});

describe("isMediaNotConfigured", () => {
  it("recognises the server's not-set-up answer", () => {
    expect(isMediaNotConfigured(new ApiError({ status: 503, code: "MEDIA_NOT_CONFIGURED", message: "x" }))).toBe(true);
    expect(isMediaNotConfigured(new ApiError({ status: 503, code: "OTHER", message: "x" }))).toBe(false);
    expect(isMediaNotConfigured(new Error("x"))).toBe(false);
  });
});
