"use client";

import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { LuShieldCheck } from "react-icons/lu";
import { Brand, FormError, Spinner, ThemeToggle } from "@/components/ui";
import { useAuth } from "@/features/auth/AuthProvider";
import { GoogleSignInButton } from "@/features/auth/GoogleSignInButton";
import { errorMessage } from "@/lib/api/errors";

export default function LoginPage() {
  const router = useRouter();
  const { status, signIn, bootError } = useAuth();
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (status === "authenticated") {
      router.replace("/dashboard");
    }
  }, [status, router]);

  const onCredential = useCallback(
    async (idToken: string) => {
      setError(null);
      setSubmitting(true);
      try {
        await signIn(idToken);
        router.replace("/dashboard");
      } catch (e) {
        setError(errorMessage(e));
        setSubmitting(false);
      }
    },
    [signIn, router],
  );

  return (
    <main className="relative flex min-h-dvh flex-col px-4 py-6 sm:px-8">
      <div className="mx-auto flex w-full max-w-[1280px] justify-end">
        <ThemeToggle />
      </div>

      <div className="mx-auto flex w-full max-w-md flex-1 flex-col items-center justify-center gap-8 py-10">
        <Brand priority className="h-24 sm:h-28" />

        <section className="panel w-full p-6 sm:p-8">
          <p className="text-xs font-semibold tracking-[0.14em] text-accent-ink uppercase">Staff console</p>
          <h1 className="mt-2 font-heading text-4xl leading-none font-semibold tracking-tight uppercase">Sign in</h1>
          <p className="mt-3 text-sm text-muted">
            Use the Google account your administrator added. Access is limited to Neelkanth Gym staff.
          </p>

          <div className="mt-6 space-y-4">
            <FormError message={error ?? bootError} />
            {status === "loading" || submitting ? (
              <div className="flex min-h-11 items-center justify-center gap-3 text-sm text-muted">
                <Spinner /> {submitting ? "Signing you in" : "Checking your session"}
              </div>
            ) : (
              <GoogleSignInButton onCredential={onCredential} onError={setError} />
            )}
          </div>

          <p className="mt-6 flex items-start gap-2 border-t border-line pt-5 text-xs text-muted">
            <LuShieldCheck className="mt-0.5 size-4 text-accent-ink" aria-hidden />
            Not on the list? Ask the gym owner to add your Google email under Staff.
          </p>
        </section>
      </div>
    </main>
  );
}
