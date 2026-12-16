package com.neelkanthgym.crm.person;

import java.util.UUID;

/** A day-pass fee was taken. The payment module records it (same transaction) so it reaches receipts and cash close. */
public record TrialFeeCollectedEvent(UUID personId, UUID locationId, UUID trialId, long amountPaise, PaymentMode mode, UUID collectedBy) {
}
