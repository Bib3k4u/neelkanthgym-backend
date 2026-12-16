package com.neelkanthgym.crm.membership;

import java.time.LocalDate;

/** The date rules from the spec, in one small place so they are easy to test. */
public final class MembershipDates {

    private MembershipDates() {
    }

    /** A 1-month plan starting 1 Jan ends 31 Jan; a 3-month plan starting 15 Jan ends 14 Apr. */
    public static LocalDate endDate(LocalDate start, int durationMonths) {
        return start.plusMonths(durationMonths).minusDays(1);
    }

    /** Start date a renewal proposes: the day after the current membership ends, or today if there is none (or it ended). */
    public static LocalDate proposedStart(LocalDate latestEnd, LocalDate today) {
        return latestEnd != null && !latestEnd.isBefore(today) ? latestEnd.plusDays(1) : today;
    }
}
