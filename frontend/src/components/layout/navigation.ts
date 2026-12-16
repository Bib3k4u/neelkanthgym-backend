import type { IconType } from "react-icons";
import { LuContact, LuFileUp, LuImages, LuLayoutDashboard, LuMegaphone, LuMapPin, LuReceipt, LuTag, LuUsers } from "react-icons/lu";
import type { Permission } from "@/lib/api/types";

export interface NavItem {
  label: string;
  href: string;
  icon: IconType;
  /** Hidden unless the person has this permission. */
  permission?: Permission;
  /** Hidden unless the person has at least one of these. */
  anyPermission?: Permission[];
}

/** One list drives the sidebar and the page-title lookup. Add new modules here. */
export const NAV_ITEMS: NavItem[] = [
  { label: "Dashboard", href: "/dashboard", icon: LuLayoutDashboard },
  { label: "Members", href: "/members", icon: LuContact, anyPermission: ["MEMBER_VIEW", "MEMBER_VIEW_ASSIGNED"] },
  { label: "Payments", href: "/payments", icon: LuReceipt, permission: "PAYMENT_VIEW" },
  { label: "Import members", href: "/import", icon: LuFileUp, permission: "IMPORT_RUN" },
  { label: "Locations", href: "/locations", icon: LuMapPin },
  { label: "Staff", href: "/staff", icon: LuUsers, permission: "STAFF_VIEW" },
  { label: "Plans & pricing", href: "/plans", icon: LuTag, permission: "PLAN_VIEW" },
  { label: "Gallery", href: "/gallery", icon: LuImages, permission: "WEBSITE_MANAGE" },
  { label: "Notices", href: "/notices", icon: LuMegaphone, permission: "NOTICE_MANAGE" },
];
