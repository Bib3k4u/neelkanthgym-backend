package com.neelkanthgym.crm.security;

/**
 * Every action that can be allowed or denied. The constant names are stored in the database, so
 * never rename one; add a new constant instead.
 */
public enum Permission {
    DASHBOARD_VIEW,
    LOCATION_MANAGE,
    STAFF_VIEW,
    STAFF_MANAGE,
    PLAN_VIEW,
    PLAN_MANAGE,
    MEMBER_VIEW,
    MEMBER_VIEW_ASSIGNED,
    MEMBER_CREATE,
    MEMBER_UPDATE,
    MEMBER_TRANSFER,
    MEMBER_DELETE,
    MEMBER_EXPORT,
    LEAD_MANAGE,
    MEMBERSHIP_SELL,
    MEMBERSHIP_EXTEND,
    DISCOUNT_APPLY,
    PAYMENT_VIEW,
    PAYMENT_VOID,
    REPORT_VIEW,
    WEBSITE_MANAGE,
    NOTICE_MANAGE,
    IMPORT_RUN,
    AUDIT_VIEW
}
