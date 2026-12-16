package com.neelkanthgym.crm.membership;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One bought period of membership. Plan name, duration and prices are copied so later catalog changes never rewrite history. */
@Entity
@Table(name = "membership")
@Getter
@Setter
@NoArgsConstructor
public class Membership extends BaseEntity {

    @Column(name = "person_id", nullable = false, updatable = false)
    private UUID personId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "plan_id", nullable = false, updatable = false)
    private UUID planId;

    @Column(name = "plan_name", nullable = false, length = 80, updatable = false)
    private String planName;

    @Column(name = "duration_months", nullable = false, updatable = false)
    private int durationMonths;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "list_price_paise", nullable = false, updatable = false)
    private long listPricePaise;

    @Column(name = "discount_paise", nullable = false, updatable = false)
    private long discountPaise;

    @Column(name = "discount_reason", length = 300, updatable = false)
    private String discountReason;

    @Column(name = "joining_fee_paise", nullable = false, updatable = false)
    private long joiningFeePaise;

    @Column(name = "joining_fee_waiver_reason", length = 300, updatable = false)
    private String joiningFeeWaiverReason;

    @Column(name = "final_paise", nullable = false, updatable = false)
    private long finalPaise;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MembershipStatus status = MembershipStatus.ACTIVE;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason", length = 300)
    private String cancelReason;

    @Column(name = "extended_days", nullable = false)
    private int extendedDays;

    @Column(nullable = false, updatable = false)
    private boolean legacy;

    @Column(name = "import_batch_id", updatable = false)
    private UUID importBatchId;

    @Column(length = 500, updatable = false)
    private String notes;
}
