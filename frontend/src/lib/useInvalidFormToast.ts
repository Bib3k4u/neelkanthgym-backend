"use client";

import { useEffect } from "react";
import { useToast } from "@/components/ui";

/**
 * Field errors sit under their field, which can be scrolled out of sight on a phone. After any form is
 * submitted, if a field is marked invalid, say so in a toast (always on screen) and bring the first bad
 * field into view. Works for every form because it listens on the document.
 */
export function useInvalidFormToast() {
  const toast = useToast();
  useEffect(() => {
    let timer: ReturnType<typeof setTimeout> | undefined;
    const onSubmit = (event: Event) => {
      const form = event.target as HTMLElement | null;
      clearTimeout(timer);
      // Validation is asynchronous, so look once it has had time to mark the fields.
      timer = setTimeout(() => {
        const bad = form?.querySelector<HTMLElement>('[aria-invalid="true"]');
        if (bad?.isConnected) {
          toast.error("Some fields need attention. Check the ones marked in red.");
          bad.scrollIntoView({ block: "center", behavior: "smooth" });
        }
      }, 300);
    };
    document.addEventListener("submit", onSubmit);
    return () => {
      document.removeEventListener("submit", onSubmit);
      clearTimeout(timer);
    };
  }, [toast]);
}
