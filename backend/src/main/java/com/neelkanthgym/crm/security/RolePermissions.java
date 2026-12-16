package com.neelkanthgym.crm.security;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Default permissions per role, plus the rule for applying per-person overrides on top. */
public final class RolePermissions {

    private static final Map<Role, Set<Permission>> DEFAULTS = new EnumMap<>(Role.class);

    static {
        DEFAULTS.put(Role.SUPER_ADMIN, EnumSet.allOf(Permission.class));
        DEFAULTS.put(Role.LOCATION_ADMIN, EnumSet.of(
                Permission.DASHBOARD_VIEW,
                Permission.STAFF_VIEW,
                Permission.PLAN_VIEW,
                Permission.MEMBER_VIEW,
                Permission.MEMBER_CREATE,
                Permission.MEMBER_UPDATE,
                Permission.MEMBER_TRANSFER,
                Permission.MEMBER_DELETE,
                Permission.LEAD_MANAGE,
                Permission.MEMBERSHIP_SELL,
                Permission.MEMBERSHIP_EXTEND,
                Permission.DISCOUNT_APPLY,
                Permission.PAYMENT_VIEW,
                Permission.IMPORT_RUN,
                Permission.REPORT_VIEW,
                Permission.WEBSITE_MANAGE,
                Permission.NOTICE_MANAGE));
        // Trainers only see the members assigned to them for now.
        DEFAULTS.put(Role.TRAINER, EnumSet.of(Permission.MEMBER_VIEW_ASSIGNED));
    }

    private RolePermissions() {
    }

    public static Set<Permission> defaultsFor(Role role) {
        return Set.copyOf(DEFAULTS.get(role));
    }

    /** Union of the role defaults, then explicit grants added and explicit denials removed. */
    public static Set<Permission> effective(Set<Role> roles, Map<Permission, Boolean> overrides) {
        Set<Permission> result = EnumSet.noneOf(Permission.class);
        roles.forEach(r -> result.addAll(DEFAULTS.get(r)));
        overrides.forEach((permission, granted) -> {
            if (Boolean.TRUE.equals(granted)) {
                result.add(permission);
            } else {
                result.remove(permission);
            }
        });
        return result;
    }
}
