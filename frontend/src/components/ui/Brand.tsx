import Image from "next/image";
import { cn } from "@/lib/cn";

/** The Neelkanth Gym logo. Shows the dark-theme or light-theme artwork to match the theme. */
export function Brand({ className, priority = false }: { className?: string; priority?: boolean }) {
  return (
    <span className="inline-flex" aria-label="Neelkanth Gym">
      <Image
        src="/images/logo-dark-v6.png"
        alt="Neelkanth Gym"
        width={640}
        height={226}
        priority={priority}
        className={cn("h-14 w-auto [[data-theme=light]_&]:hidden", className)}
      />
      <Image
        src="/images/logo-light-v6.png"
        alt=""
        aria-hidden
        width={640}
        height={226}
        priority={priority}
        className={cn("hidden h-14 w-auto [[data-theme=light]_&]:block", className)}
      />
    </span>
  );
}
