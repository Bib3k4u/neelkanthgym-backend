import { cn } from "@/lib/cn";
import { initials } from "@/lib/format";

const sizes = { sm: "size-8 text-xs", md: "size-10 text-sm", lg: "size-16 text-xl" } as const;

/** Profile photo, or the person's initials when there is none. */
export function Avatar({
  name,
  photoUrl,
  size = "md",
  className,
}: {
  name: string;
  photoUrl?: string;
  size?: keyof typeof sizes;
  className?: string;
}) {
  const base = cn("inline-flex shrink-0 items-center justify-center rounded-full font-bold", sizes[size], className);
  if (photoUrl) {
    // eslint-disable-next-line @next/next/no-img-element -- remote CDN photos; no optimisation config needed
    return <img src={photoUrl} alt={name} className={cn(base, "object-cover")} />;
  }
  return (
    <span aria-label={name} role="img" className={cn(base, "bg-accent/20 text-accent-ink ring-1 ring-accent-ink/30")}>
      {initials(name)}
    </span>
  );
}
