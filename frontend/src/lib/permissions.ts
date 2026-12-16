import type { Permission, Role } from "@/lib/api/types";

/**
 * Labels and defaults for the access screens. The server is the authority (it decides every
 * request and returns each person's effective permissions); this mirror only explains the
 * defaults to humans, so keep it in step with RolePermissions.java.
 */

export const ROLE_LABEL: Record<Role, string> = {
  SUPER_ADMIN: "Super admin",
  LOCATION_ADMIN: "Location admin",
  TRAINER: "Trainer",
};

export const ROLE_HINT: Record<Role, string> = {
  SUPER_ADMIN: "Full access to every location, staff, plans and settings.",
  LOCATION_ADMIN: "Runs one or more locations: members, sales and payments there.",
  TRAINER: "Sees the members assigned to them.",
};

export const ALL_ROLES: Role[] = ["SUPER_ADMIN", "LOCATION_ADMIN", "TRAINER"];

export const PERMISSION_GROUPS: { label: string; items: { key: Permission; label: string }[] }[] = [
  {
    label: "Overview",
    items: [{ key: "DASHBOARD_VIEW", label: "View dashboard" }],
  },
  {
    label: "Setup",
    items: [
      { key: "LOCATION_MANAGE", label: "Manage locations" },
      { key: "STAFF_VIEW", label: "View staff" },
      { key: "STAFF_MANAGE", label: "Manage staff and access" },
      { key: "PLAN_VIEW", label: "View plans and prices" },
      { key: "PLAN_MANAGE", label: "Manage plans and prices" },
    ],
  },
  {
    label: "Members",
    items: [
      { key: "MEMBER_VIEW", label: "View all members" },
      { key: "MEMBER_VIEW_ASSIGNED", label: "View assigned members" },
      { key: "MEMBER_CREATE", label: "Add members" },
      { key: "MEMBER_UPDATE", label: "Edit members" },
      { key: "MEMBER_TRANSFER", label: "Transfer members" },
      { key: "MEMBER_DELETE", label: "Delete members" },
      { key: "MEMBER_EXPORT", label: "Export members" },
      { key: "LEAD_MANAGE", label: "Manage trials and leads" },
    ],
  },
  {
    label: "Sales and money",
    items: [
      { key: "MEMBERSHIP_SELL", label: "Sell and renew memberships" },
      { key: "MEMBERSHIP_EXTEND", label: "Extend memberships" },
      { key: "DISCOUNT_APPLY", label: "Give discounts" },
      { key: "PAYMENT_VIEW", label: "View payments" },
      { key: "PAYMENT_VOID", label: "Void payments" },
    ],
  },
  {
    label: "Admin",
    items: [
      { key: "REPORT_VIEW", label: "View reports" },
      { key: "WEBSITE_MANAGE", label: "Manage website content" },
      { key: "NOTICE_MANAGE", label: "Publish notices" },
      { key: "IMPORT_RUN", label: "Import data" },
      { key: "AUDIT_VIEW", label: "View audit log" },
    ],
  },
];

const ALL_PERMISSIONS: Permission[] = PERMISSION_GROUPS.flatMap((g) => g.items.map((i) => i.key));

const ROLE_DEFAULTS: Record<Role, Permission[]> = {
  SUPER_ADMIN: ALL_PERMISSIONS,
  LOCATION_ADMIN: [
    "DASHBOARD_VIEW",
    "STAFF_VIEW",
    "PLAN_VIEW",
    "MEMBER_VIEW",
    "MEMBER_CREATE",
    "MEMBER_UPDATE",
    "MEMBER_TRANSFER",
    "MEMBER_DELETE",
    "LEAD_MANAGE",
    "MEMBERSHIP_SELL",
    "MEMBERSHIP_EXTEND",
    "DISCOUNT_APPLY",
    "PAYMENT_VIEW",
    "REPORT_VIEW",
    "WEBSITE_MANAGE",
    "NOTICE_MANAGE",
  ],
  TRAINER: ["MEMBER_VIEW_ASSIGNED"],
};

/** What the chosen roles allow before any per-person override. */
export function defaultPermissions(roles: Role[]): Set<Permission> {
  return new Set(roles.flatMap((r) => ROLE_DEFAULTS[r]));
}
