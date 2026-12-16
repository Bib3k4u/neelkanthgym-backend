package com.neelkanthgym.crm.person;

import java.util.UUID;

/**
 * Published inside the delete transaction, before the person row goes. Modules that hold data about the person
 * remove it, or refuse (by throwing) when it must be kept. Listeners run in {@code @Order} sequence.
 */
public record PersonDeletionEvent(UUID personId) {

    /** Payments are removed first, then memberships (a payment points at its membership). */
    public static final int PAYMENTS = 10;
    public static final int MEMBERSHIPS = 20;
}
