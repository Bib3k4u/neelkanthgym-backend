"use client";

import { useEffect, useRef, useState } from "react";
import { FcGoogle } from "react-icons/fc";
import { buttonStyles } from "@/components/ui";
import { cn } from "@/lib/cn";
import { GOOGLE_CLIENT_ID } from "@/lib/config";

interface GoogleCredentialResponse {
  credential: string;
}

interface GoogleAccountsId {
  initialize: (config: {
    client_id: string;
    callback: (response: GoogleCredentialResponse) => void;
    auto_select?: boolean;
    cancel_on_tap_outside?: boolean;
  }) => void;
  renderButton: (element: HTMLElement, options: Record<string, string | number>) => void;
}

declare global {
  interface Window {
    google?: { accounts: { id: GoogleAccountsId } };
  }
}

const SCRIPT_SRC = "https://accounts.google.com/gsi/client";
let scriptPromise: Promise<void> | null = null;
let initialisedFor: string | null = null;
let credentialHandler: ((credential: string) => void) | null = null;

function loadGoogleScript(): Promise<void> {
  scriptPromise ??= new Promise<void>((resolve, reject) => {
    if (window.google) {
      resolve();
      return;
    }
    const script = document.createElement("script");
    script.src = SCRIPT_SRC;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => {
      scriptPromise = null;
      reject(new Error("Could not load Google sign-in"));
    };
    document.head.appendChild(script);
  });
  return scriptPromise;
}

/**
 * Sign in with Google. Google's rendered button is an iframe we cannot style, so we draw our own
 * button and lay Google's real (invisible) one exactly over it: it looks like the rest of the app,
 * and the click still goes to Google, which hands back an ID token (the credential). The caller
 * sends that token to our API, which verifies it and decides whether this person is staff.
 */
export function GoogleSignInButton({
  onCredential,
  onError,
}: {
  onCredential: (idToken: string) => void;
  onError: (message: string) => void;
}) {
  const wrapper = useRef<HTMLDivElement>(null);
  const container = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(0);

  useEffect(() => {
    credentialHandler = onCredential;
    return () => {
      credentialHandler = null;
    };
  }, [onCredential]);

  // Google only accepts a pixel width (200-400), so follow the wrapper's width.
  useEffect(() => {
    const element = wrapper.current;
    if (!element) {
      return;
    }
    const observer = new ResizeObserver(([entry]) => {
      const next = Math.round(Math.min(400, Math.max(200, entry?.contentRect.width ?? 0)));
      setWidth((current) => (current === next ? current : next));
    });
    observer.observe(element);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    let cancelled = false;
    if (!GOOGLE_CLIENT_ID) {
      onError("Google sign-in is not configured (NEXT_PUBLIC_GOOGLE_CLIENT_ID is missing).");
      return;
    }
    if (width === 0) {
      return;
    }
    loadGoogleScript()
      .then(() => {
        const google = window.google;
        const element = container.current;
        if (cancelled || !google || !element) {
          return;
        }
        if (initialisedFor !== GOOGLE_CLIENT_ID) {
          google.accounts.id.initialize({
            client_id: GOOGLE_CLIENT_ID,
            callback: (response) => credentialHandler?.(response.credential),
            auto_select: false,
            cancel_on_tap_outside: true,
          });
          initialisedFor = GOOGLE_CLIENT_ID;
        }
        element.innerHTML = "";
        google.accounts.id.renderButton(element, { type: "standard", size: "large", text: "signin_with", width });
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          onError(error instanceof Error ? error.message : "Could not load Google sign-in");
        }
      });
    return () => {
      cancelled = true;
    };
  }, [width, onError]);

  return (
    <div ref={wrapper} className="group relative">
      <div
        aria-hidden
        className={cn(
          buttonStyles("secondary", "md", "w-full gap-3"),
          "pointer-events-none group-hover:border-accent/60 group-hover:bg-foreground/10 group-focus-within:outline-2 group-focus-within:outline-offset-2 group-focus-within:outline-accent",
        )}
      >
        <FcGoogle className="size-5" />
        Continue with Google
      </div>
      {/* Google's real button, stretched over ours and invisible. Scaled a little so the whole 44px is clickable. */}
      <div className="absolute inset-0 flex scale-y-[1.12] items-center justify-center overflow-hidden rounded-full opacity-[0.01]">
        <div ref={container} />
      </div>
    </div>
  );
}
