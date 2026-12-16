import type { ComponentProps } from "react";
import { LuSearch } from "react-icons/lu";
import { cn } from "@/lib/cn";
import { controlStyles } from "./fields";

export function SearchInput({ className, ...props }: ComponentProps<"input">) {
  return (
    <div className={cn("relative w-full sm:w-72", className)}>
      <LuSearch aria-hidden className="pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted" />
      <input type="search" className={cn(controlStyles, "h-10 pl-10")} {...props} />
    </div>
  );
}
