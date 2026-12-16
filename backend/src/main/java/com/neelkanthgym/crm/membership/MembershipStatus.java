package com.neelkanthgym.crm.membership;

public enum MembershipStatus {
    ACTIVE,
    /** Voided with its payment. Kept for the record; ignored for dates and the joining fee. */
    CANCELLED
}
