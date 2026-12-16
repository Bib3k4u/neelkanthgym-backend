/** Public runtime settings (NEXT_PUBLIC_* are inlined at build time). */
export const API_URL = (process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080").replace(/\/$/, "");
export const GOOGLE_CLIENT_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID ?? "";
export const THEME_STORAGE_KEY = "neelkanth-theme";
