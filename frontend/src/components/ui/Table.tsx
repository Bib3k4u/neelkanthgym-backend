import type { ComponentProps } from "react";
import { cn } from "@/lib/cn";

/** Responsive data table. Wrap rows in <Table>; it scrolls sideways on small screens. */
export function Table({ className, ...props }: ComponentProps<"table">) {
  return (
    <div className="-mx-5 overflow-x-auto sm:-mx-6">
      <table className={cn("w-full min-w-[40rem] border-collapse text-left text-sm", className)} {...props} />
    </div>
  );
}

export function Th({ className, ...props }: ComponentProps<"th">) {
  return (
    <th
      className={cn(
        "border-b border-line px-5 py-3 text-xs font-semibold tracking-wider text-muted uppercase first:pl-5 last:pr-5 sm:first:pl-6 sm:last:pr-6",
        className,
      )}
      {...props}
    />
  );
}

export function Td({ className, ...props }: ComponentProps<"td">) {
  return (
    <td
      className={cn("border-b border-line px-5 py-3.5 align-middle first:pl-5 last:pr-5 sm:first:pl-6 sm:last:pr-6", className)}
      {...props}
    />
  );
}

export function Tr({ className, ...props }: ComponentProps<"tr">) {
  return <tr className={cn("transition-colors last:[&>td]:border-b-0 hover:bg-foreground/[0.03]", className)} {...props} />;
}
