package com.neelkanthgym.crm.payment;

import java.util.UUID;

/** A payment was voided. The membership module cancels the membership the payment bought. */
public record PaymentVoidedEvent(UUID paymentId, UUID personId, UUID membershipId, UUID locationId, PaymentType type, String reason) {
}
