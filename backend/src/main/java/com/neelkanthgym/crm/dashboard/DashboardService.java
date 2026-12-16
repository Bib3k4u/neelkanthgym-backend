package com.neelkanthgym.crm.dashboard;

import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.dashboard.DashboardDtos.Collections;
import com.neelkanthgym.crm.dashboard.DashboardDtos.LocationRow;
import com.neelkanthgym.crm.dashboard.DashboardDtos.People;
import com.neelkanthgym.crm.dashboard.DashboardDtos.Summary;
import com.neelkanthgym.crm.person.PaymentMode;
import com.neelkanthgym.crm.security.AccessPolicy;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.StaffPrincipal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Head counts and today's takings for the owner and the location admins. A handful of grouped queries (one per
 * topic, never per member), all answered from indexed columns, so it stays fast with thousands of members.
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    public static final int RECENTLY_EXPIRED_DAYS = 30;

    private final JdbcClient jdbc;
    private final CurrentUser currentUser;
    private final AccessPolicy access;
    private final BusinessClock clock;

    private record Loc(UUID id, String code, String name) {
    }

    @Transactional(readOnly = true)
    public Summary summary(UUID locationId, Integer expiringDaysParam, PaymentMode mode) {
        StaffPrincipal me = currentUser.require();
        int expiringDays = expiringDaysParam == null ? 7 : Math.min(Math.max(expiringDaysParam, 1), 60);
        LocalDate today = clock.today();

        List<Loc> locations = jdbc.sql("SELECT id, code, name FROM location WHERE active ORDER BY name")
                .query((rs, n) -> new Loc(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"))).list();
        if (locationId != null) {
            access.requireLocation(locationId);
            locations = locations.stream().filter(l -> l.id().equals(locationId)).toList();
        } else if (!me.isSuperAdmin()) {
            locations = locations.stream().filter(l -> me.locationIds().contains(l.id())).toList();
        }
        if (locations.isEmpty()) {
            return new Summary(today, expiringDays, RECENTLY_EXPIRED_DAYS, empty(), null, List.of());
        }
        List<UUID> ids = locations.stream().map(Loc::id).toList();

        Map<UUID, People> peopleByLocation = peopleCounts(ids, today, expiringDays);
        boolean money = me.has(Permission.PAYMENT_VIEW);
        Map<UUID, Long> todayByLocation = new HashMap<>();
        Collections collections = null;
        if (money) {
            collections = collections(ids, today, mode, todayByLocation);
        }
        List<LocationRow> rows = new ArrayList<>();
        List<People> all = new ArrayList<>();
        for (Loc l : locations) {
            People p = peopleByLocation.getOrDefault(l.id(), empty());
            all.add(p);
            rows.add(new LocationRow(l.id(), l.code(), l.name(), p, money ? todayByLocation.getOrDefault(l.id(), 0L) : null));
        }
        return new Summary(today, expiringDays, RECENTLY_EXPIRED_DAYS, sum(all), collections, rows);
    }

    private Map<UUID, People> peopleCounts(List<UUID> ids, LocalDate today, int expiringDays) {
        Map<UUID, People> result = new HashMap<>();
        jdbc.sql("""
                SELECT location_id,
                  count(*) FILTER (WHERE stage = 'MEMBER' AND paid_until >= :today) AS active,
                  count(*) FILTER (WHERE stage = 'MEMBER' AND paid_until BETWEEN :today AND :soon) AS expiring,
                  count(*) FILTER (WHERE stage = 'MEMBER' AND paid_until < :today AND paid_until >= :recent) AS expired_recent,
                  count(*) FILTER (WHERE stage = 'MEMBER' AND paid_until < :today) AS expired_total,
                  count(*) FILTER (WHERE stage = 'MEMBER' AND paid_until IS NULL) AS no_plan,
                  count(*) FILTER (WHERE stage = 'MEMBER' AND joined_on >= :monthStart) AS new_members,
                  count(*) FILTER (WHERE stage = 'LEAD') AS leads,
                  count(*) FILTER (WHERE stage = 'TRIAL') AS trials,
                  count(*) FILTER (WHERE stage IN ('LEAD', 'TRIAL') AND follow_up_date <= :today
                                   AND COALESCE(follow_up_status, 'NEW') NOT IN ('JOINED', 'NOT_INTERESTED')) AS due
                FROM person WHERE location_id IN (:ids) GROUP BY location_id
                """)
                .param("today", today).param("soon", today.plusDays(expiringDays))
                .param("recent", today.minusDays(RECENTLY_EXPIRED_DAYS)).param("monthStart", today.withDayOfMonth(1))
                .param("ids", ids)
                .query((rs, n) -> result.put(rs.getObject("location_id", UUID.class), new People(rs.getLong("active"),
                        rs.getLong("expiring"), rs.getLong("expired_recent"), rs.getLong("expired_total"), rs.getLong("no_plan"),
                        rs.getLong("new_members"), rs.getLong("leads"), rs.getLong("trials"), rs.getLong("due"))))
                .list();
        return result;
    }

    private Collections collections(List<UUID> ids, LocalDate today, PaymentMode mode, Map<UUID, Long> todayByLocation) {
        Instant dayStart = clock.startOfDay(today);
        Instant monthStart = clock.startOfDay(today.withDayOfMonth(1));
        Map<PaymentMode, Long> byMode = new EnumMap<>(PaymentMode.class);
        long[] totals = new long[3]; // today, today count, month
        jdbc.sql("""
                SELECT location_id, mode,
                  COALESCE(SUM(amount_paise) FILTER (WHERE paid_at >= :dayStart), 0) AS today_total,
                  count(*) FILTER (WHERE paid_at >= :dayStart) AS today_count,
                  COALESCE(SUM(amount_paise), 0) AS month_total
                FROM payment
                WHERE location_id IN (:ids) AND paid_at >= :monthStart AND amount_known
                GROUP BY location_id, mode
                """)
                .param("ids", ids).param("dayStart", java.sql.Timestamp.from(dayStart)).param("monthStart", java.sql.Timestamp.from(monthStart))
                .query((rs, n) -> {
                    PaymentMode rowMode = PaymentMode.valueOf(rs.getString("mode"));
                    long t = rs.getLong("today_total");
                    // The by-mode strip always shows every mode, so the filter chips can show what each would give.
                    byMode.merge(rowMode, t, Long::sum);
                    if (mode == null || mode == rowMode) {
                        todayByLocation.merge(rs.getObject("location_id", UUID.class), t, Long::sum);
                        totals[0] += t;
                        totals[1] += rs.getLong("today_count");
                        totals[2] += rs.getLong("month_total");
                    }
                    return null;
                }).list();
        return new Collections(totals[0], totals[1], totals[2], byMode);
    }

    private static People empty() {
        return new People(0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static People sum(List<People> list) {
        long[] t = new long[9];
        for (People p : list) {
            t[0] += p.activeMembers();
            t[1] += p.expiringSoon();
            t[2] += p.expiredRecently();
            t[3] += p.expiredTotal();
            t[4] += p.membersWithoutPlan();
            t[5] += p.newMembersThisMonth();
            t[6] += p.leads();
            t[7] += p.trials();
            t[8] += p.followUpsDue();
        }
        return new People(t[0], t[1], t[2], t[3], t[4], t[5], t[6], t[7], t[8]);
    }
}
