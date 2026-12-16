import type { IconType } from "react-icons";
import { LuGlobe, LuLayoutDashboard, LuMapPin, LuReceipt, LuUsers } from "react-icons/lu";
import type { Permission } from "@/lib/api/types";

export interface NavTab {
  label: string;
  href: string;
  /** Hidden unless the person has this permission. */
  permission?: Permission;
  /** Hidden unless the person has at least one of these. */
  anyPermission?: Permission[];
}

/** One entry in the sidebar and the bottom bar; its pages show as tabs at the top of each page. */
export interface NavSection {
  label: string;
  /** Shorter name for the phone's tab bar, where each button is narrow. */
  short?: string;
  icon: IconType;
  tabs: NavTab[];
}

/** One list drives the sidebar, the mobile bottom bar and the page tabs. Add new modules here. */
export const NAV_SECTIONS: NavSection[] = [
  { label: "Dashboard", short: "Home", icon: LuLayoutDashboard, tabs: [{ label: "Dashboard", href: "/dashboard" }] },
  {
    label: "People",
    icon: LuUsers,
    tabs: [
      { label: "Members", href: "/members", anyPermission: ["MEMBER_VIEW", "MEMBER_VIEW_ASSIGNED"] },
      { label: "Staff", href: "/staff", permission: "STAFF_VIEW" },
      { label: "Import members", href: "/import", permission: "IMPORT_RUN" },
    ],
  },
  {
    label: "Billing",
    icon: LuReceipt,
    tabs: [
      { label: "Payments", href: "/payments", permission: "PAYMENT_VIEW" },
      { label: "Plans & pricing", href: "/plans", permission: "PLAN_VIEW" },
    ],
  },
  {
    label: "Website",
    icon: LuGlobe,
    tabs: [
      { label: "Gym photos", href: "/gallery", permission: "WEBSITE_MANAGE" },
      { label: "Team photos", href: "/team", permission: "WEBSITE_MANAGE" },
      { label: "Notices", href: "/notices", permission: "NOTICE_MANAGE" },
    ],
  },
  { label: "Locations", icon: LuMapPin, tabs: [{ label: "Locations", href: "/locations" }] },
];

export const isOnTab = (pathname: string, href: string) => pathname === href || pathname.startsWith(`${href}/`);

/** The sections a person can see, each with only the tabs they may open. Sections with no tabs are dropped. */
export function visibleSections(can: (p: Permission) => boolean) {
  return NAV_SECTIONS.map((section) => {
    const tabs = section.tabs.filter((t) => (!t.permission || can(t.permission)) && (!t.anyPermission || t.anyPermission.some(can)));
    return { ...section, tabs, href: tabs[0]?.href ?? "" };
  }).filter((s) => s.tabs.length > 0);
}
export type VisibleSection = ReturnType<typeof visibleSections>[number];
