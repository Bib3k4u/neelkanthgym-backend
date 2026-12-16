"use client";

import Link from "next/link";
import { LuCheck, LuChevronRight } from "react-icons/lu";
import { Badge, Card, CardHeader } from "@/components/ui";
import { cn } from "@/lib/cn";
import type { Location, Plan } from "@/lib/api/types";

interface Step {
  title: string;
  detail: string;
  href: string;
  done: boolean;
}

/** Derived from real data, so it ticks itself off as the owner fills the system in. */
export function SetupChecklist({ locations, plans, staffCount }: { locations: Location[]; plans: Plan[]; staffCount: number }) {
  const cells = plans.flatMap((p) => p.locations.filter((c) => c.available));
  const steps: Step[] = [
    {
      title: "Check your locations",
      detail: "Address, phone and WhatsApp number for each branch.",
      href: "/locations",
      done: locations.length > 0 && locations.every((l) => !!l.phone),
    },
    {
      title: "Price your plans",
      detail: "Set a price for every plan at every location where it is sold.",
      href: "/plans",
      done: cells.length > 0 && cells.every((c) => !!c.current),
    },
    {
      title: "Add your team",
      detail: "Create a login for each location admin and trainer.",
      href: "/staff",
      done: staffCount > 1,
    },
  ];
  const remaining = steps.filter((s) => !s.done).length;
  if (remaining === 0) {
    return null;
  }

  return (
    <Card>
      <CardHeader title="Get set up" description="A few things to finish before the gym starts using the CRM." actions={<Badge tone="accent">{remaining} to go</Badge>} />
      <ol className="divide-y divide-line">
        {steps.map((step) => (
          <li key={step.title}>
            <Link href={step.href} className="group -mx-2 flex items-center gap-4 rounded-xl px-2 py-3.5 transition hover:bg-foreground/[0.04]">
              <span
                className={cn(
                  "flex size-8 shrink-0 items-center justify-center rounded-full border",
                  step.done ? "border-success/40 bg-success/15 text-success" : "border-line text-transparent",
                )}
              >
                <LuCheck className="size-4" />
              </span>
              <span className="min-w-0 flex-1">
                <span className={cn("block text-sm font-bold", step.done && "text-muted line-through")}>{step.title}</span>
                <span className="block text-sm text-muted">{step.detail}</span>
              </span>
              <LuChevronRight className="size-4 text-muted transition group-hover:translate-x-0.5 group-hover:text-foreground" />
            </Link>
          </li>
        ))}
      </ol>
    </Card>
  );
}

