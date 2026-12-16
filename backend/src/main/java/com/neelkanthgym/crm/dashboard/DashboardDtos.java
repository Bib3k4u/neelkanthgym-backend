package com.neelkanthgym.crm.dashboard;

import com.neelkanthgym.crm.person.PaymentMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    /** Head counts. Every number here has a matching filter on the member list, so each card can link to its list. */
    public record People(
            long activeMembers,
            long expiringSoon,
            long expiredRecently,
            long expiredTotal,
            long membersWithoutPlan,
            long newMembersThisMonth,
            long leads,
            long trials,
            long followUpsDue) {
    }

    public record Collections(long todayPaise, long todayCount, long monthPaise, Map<PaymentMode, Long> todayByMode) {
    }

    public record LocationRow(UUID locationId, String code, String name, People people, Long todayPaise) {
    }

    public record Summary(
            LocalDate asOf,
            int expiringDays,
            int recentlyExpiredDays,
            People people,
            /** Only for people who may see payments. */
            Collections collections,
            List<LocationRow> locations) {
    }
}
