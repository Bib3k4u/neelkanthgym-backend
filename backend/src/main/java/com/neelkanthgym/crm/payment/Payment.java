package com.neelkanthgym.crm.payment;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import com.neelkanthgym.crm.person.PaymentMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Money taken at the counter. Rows are never edited or deleted (the only exception is rolling back a whole
 * bulk import): a mistake is voided, which stamps the original and adds a negative reversal row.
 */
@Entity
@Table(name = "payment")
@Getter
@Setter
@NoArgsConstructor
public class Payment extends BaseEntity {

    @Column(name = "receipt_no", length = 30, updatable = false)
    private String receiptNo;

    @Column(name = "fin_year", length = 7, updatable = false)
    private String finYear;

    @Column(name = "receipt_seq", updatable = false)
    private Integer receiptSeq;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "person_id", nullable = false, updatable = false)
    private UUID personId;

    @Column(name = "membership_id", updatable = false)
    private UUID membershipId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12, updatable = false)
    private PaymentType type;

    /** Negative only for a reversal row. */
    @Column(name = "amount_paise", nullable = false, updatable = false)
    private long amountPaise;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 14, updatable = false)
    private PaymentMode mode;

    @Column(length = 80, updatable = false)
    private String reference;

    /** The signed-in staff member who took the money (null only for imported history with no known collector). */
    @Column(name = "collected_by", updatable = false)
    private UUID collectedBy;

    @Column(name = "paid_at", nullable = false, updatable = false)
    private Instant paidAt;

    @Column(length = 500, updatable = false)
    private String notes;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Column(name = "voided_by")
    private UUID voidedBy;

    @Column(name = "void_reason", length = 300)
    private String voidReason;

    @Column(name = "reverses_payment_id", updatable = false)
    private UUID reversesPaymentId;

    /** False for imported history where the amount was not given; excluded from revenue. */
    @Column(name = "amount_known", nullable = false, updatable = false)
    private boolean amountKnown = true;

    @Column(nullable = false, updatable = false)
    private boolean legacy;

    @Column(name = "import_batch_id", updatable = false)
    private UUID importBatchId;
}
