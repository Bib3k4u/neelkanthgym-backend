package com.neelkanthgym.crm.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RolePermissionsTest {

    @Test
    void superAdminHasEverything() {
        assertThat(RolePermissions.effective(Set.of(Role.SUPER_ADMIN), Map.of()))
                .containsAll(EnumSet.allOf(Permission.class));
    }

    @Test
    void locationAdminCannotManageStaffPlansOrVoidPayments() {
        assertThat(RolePermissions.effective(Set.of(Role.LOCATION_ADMIN), Map.of()))
                .contains(Permission.MEMBERSHIP_SELL, Permission.DISCOUNT_APPLY, Permission.IMPORT_RUN)
                .doesNotContain(Permission.STAFF_MANAGE, Permission.PLAN_MANAGE, Permission.PAYMENT_VOID,
                        Permission.LOCATION_MANAGE);
    }

    @Test
    void trainerOnlySeesAssignedMembers() {
        assertThat(RolePermissions.effective(Set.of(Role.TRAINER), Map.of()))
                .containsExactly(Permission.MEMBER_VIEW_ASSIGNED);
    }

    @Test
    void personWhoIsBothAdminAndTrainerGetsTheUnion() {
        assertThat(RolePermissions.effective(Set.of(Role.LOCATION_ADMIN, Role.TRAINER), Map.of()))
                .contains(Permission.MEMBER_VIEW, Permission.MEMBER_VIEW_ASSIGNED);
    }

    @Test
    void overridesGrantAndRevoke() {
        Set<Permission> result = RolePermissions.effective(Set.of(Role.LOCATION_ADMIN),
                Map.of(Permission.PAYMENT_VOID, true, Permission.DISCOUNT_APPLY, false));
        assertThat(result).contains(Permission.PAYMENT_VOID).doesNotContain(Permission.DISCOUNT_APPLY);
    }
}
