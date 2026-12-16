import { request, session } from "./client";
import type { AuthResponse } from "./types";

export async function loginWithGoogle(idToken: string): Promise<AuthResponse> {
  const auth = await request<AuthResponse>("/api/v1/auth/google", {
    method: "POST",
    body: { idToken },
    authenticated: false,
  });
  session.setToken(auth.accessToken);
  return auth;
}

export async function logout(): Promise<void> {
  try {
    await request<void>("/api/v1/auth/logout", { method: "POST", authenticated: false });
  } finally {
    session.setToken(null);
  }
}
