"use client";

import { useQueryClient } from "@tanstack/react-query";
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { loginWithGoogle, logout } from "@/lib/api/auth";
import { refreshSession, session } from "@/lib/api/client";
import { errorMessage } from "@/lib/api/errors";
import type { Permission, Staff } from "@/lib/api/types";

type Status = "loading" | "authenticated" | "anonymous";

interface AuthContextValue {
  status: Status;
  user: Staff | null;
  /** Set when the app could not even reach the server on start-up. */
  bootError: string | null;
  isSuperAdmin: boolean;
  can: (permission: Permission) => boolean;
  signIn: (googleIdToken: string) => Promise<void>;
  signOut: () => Promise<void>;
  /** Replace the cached user after they edit their own profile. */
  setUser: (staff: Staff) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [status, setStatus] = useState<Status>("loading");
  const [user, setUser] = useState<Staff | null>(null);
  const [bootError, setBootError] = useState<string | null>(null);

  const clearSession = useCallback(() => {
    session.setToken(null);
    setUser(null);
    setStatus("anonymous");
    queryClient.clear();
  }, [queryClient]);

  // Restore the session from the refresh cookie when the app opens.
  useEffect(() => {
    let cancelled = false;
    refreshSession()
      .then((auth) => {
        if (cancelled) {
          return;
        }
        if (auth) {
          setUser(auth.staff);
          setStatus("authenticated");
        } else {
          setStatus("anonymous");
        }
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setBootError(errorMessage(error));
          setStatus("anonymous");
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  // If a later refresh fails, the session is gone: send the person back to sign in.
  useEffect(() => {
    session.onExpired(clearSession);
    return () => session.onExpired(null);
  }, [clearSession]);

  const signIn = useCallback(async (googleIdToken: string) => {
    const auth = await loginWithGoogle(googleIdToken);
    setBootError(null);
    setUser(auth.staff);
    setStatus("authenticated");
  }, []);

  const signOut = useCallback(async () => {
    try {
      await logout();
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const value = useMemo<AuthContextValue>(() => {
    const granted = new Set(user?.effectivePermissions ?? []);
    return {
      status,
      user,
      bootError,
      isSuperAdmin: user?.roles.includes("SUPER_ADMIN") ?? false,
      can: (permission) => granted.has(permission),
      signIn,
      signOut,
      setUser,
    };
  }, [status, user, bootError, signIn, signOut]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used inside <AuthProvider>");
  }
  return ctx;
}

/** The signed-in staff member. Only call from screens behind the auth guard. */
export function useCurrentUser(): Staff {
  const { user } = useAuth();
  if (!user) {
    throw new Error("useCurrentUser called without a signed-in user");
  }
  return user;
}
