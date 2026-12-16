import { api } from "./client";
import { ApiError } from "./errors";

export type UploadPurpose = "STAFF_PHOTO" | "GALLERY";

/** Everything the browser needs to send one image straight to Cloudinary. */
export interface UploadTicket {
  cloudName: string;
  apiKey: string;
  timestamp: number;
  signature: string;
  folder: string;
  allowedFormats: string;
  uploadUrl: string;
  maxBytes: number;
}

/** Cloudinary's proof that the upload happened; the server checks the signature before trusting it. */
export interface UploadReceipt {
  publicId: string;
  version: number;
  signature: string;
}

export interface UploadedImage extends UploadReceipt {
  width?: number;
  height?: number;
  bytes?: number;
  format?: string;
}

export const ALLOWED_IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"] as const;
export const MAX_IMAGE_BYTES = 10 * 1024 * 1024;

/** A readable reason the file cannot be used, or null when it is fine. Checked before anything is uploaded. */
export function imageProblem(file: { name: string; type: string; size: number }, maxBytes = MAX_IMAGE_BYTES): string | null {
  if (!(ALLOWED_IMAGE_TYPES as readonly string[]).includes(file.type)) {
    return `${file.name}: only JPG, PNG or WebP photos can be used`;
  }
  if (file.size <= 0) {
    return `${file.name}: the file is empty`;
  }
  if (file.size > maxBytes) {
    return `${file.name}: larger than ${Math.round(maxBytes / (1024 * 1024))} MB. Please choose a smaller photo`;
  }
  return null;
}

interface CloudinaryResponse {
  public_id?: string;
  version?: number;
  signature?: string;
  width?: number;
  height?: number;
  bytes?: number;
  format?: string;
  error?: { message?: string };
}

export const mediaApi = {
  ticket: (purpose: UploadPurpose) => api.post<UploadTicket>("/api/v1/media/upload-ticket", { purpose }),

  /** Asks the CRM for a signed ticket, then sends the file directly to Cloudinary (it never passes through our server). */
  async upload(file: File, purpose: UploadPurpose): Promise<UploadedImage> {
    const problem = imageProblem(file);
    if (problem) {
      throw new ApiError({ status: 400, code: "INVALID_IMAGE", message: problem });
    }
    const ticket = await mediaApi.ticket(purpose);
    const form = new FormData();
    form.set("file", file);
    form.set("api_key", ticket.apiKey);
    form.set("timestamp", String(ticket.timestamp));
    form.set("signature", ticket.signature);
    form.set("folder", ticket.folder);
    form.set("allowed_formats", ticket.allowedFormats);

    let response: Response;
    try {
      response = await fetch(ticket.uploadUrl, { method: "POST", body: form });
    } catch {
      throw new ApiError({ status: 0, code: "UPLOAD_FAILED", message: "Could not reach the image service. Check your connection and try again." });
    }
    const body = (await response.json().catch(() => ({}))) as CloudinaryResponse;
    if (!response.ok || !body.public_id || body.version === undefined || !body.signature) {
      throw new ApiError({
        status: response.status,
        code: "UPLOAD_FAILED",
        message: body.error?.message ? `The image service refused the photo: ${body.error.message}` : "The photo could not be uploaded. Please try again.",
      });
    }
    return {
      publicId: body.public_id,
      version: body.version,
      signature: body.signature,
      width: body.width,
      height: body.height,
      bytes: body.bytes,
      format: body.format,
    };
  },
};

/** True when the server says image storage has not been configured yet. */
export function isMediaNotConfigured(error: unknown): boolean {
  return error instanceof ApiError && error.code === "MEDIA_NOT_CONFIGURED";
}
