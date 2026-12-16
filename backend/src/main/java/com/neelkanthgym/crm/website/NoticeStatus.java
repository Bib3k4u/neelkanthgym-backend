package com.neelkanthgym.crm.website;

import java.time.LocalDate;

/** Where a notice stands today. Only LIVE notices reach the website. */
public enum NoticeStatus {
    DRAFT, SCHEDULED, LIVE, ENDED;

    public static NoticeStatus of(Notice n, LocalDate today) {
        if (!n.isPublished()) {
            return DRAFT;
        }
        if (today.isBefore(n.getStartsOn())) {
            return SCHEDULED;
        }
        if (n.getEndsOn() != null && today.isAfter(n.getEndsOn())) {
            return ENDED;
        }
        return LIVE;
    }
}
