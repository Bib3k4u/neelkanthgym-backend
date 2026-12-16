package com.neelkanthgym.crm.person;

/** Where a person stands today, worked out from the end of their latest paid membership. */
public enum MembershipStanding {
    /** Paid up to today or later. */
    ACTIVE,
    /** Had a membership and it has ended. */
    EXPIRED,
    /** Never had one. */
    NONE
}
