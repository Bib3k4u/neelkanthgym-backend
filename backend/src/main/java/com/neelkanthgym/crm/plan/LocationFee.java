package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One version of a branch fee (joining fee, day pass). Zero means "no fee". */
@Entity
@Table(name = "location_fee")
@Getter
@Setter
@NoArgsConstructor
public class LocationFee extends BaseEntity {

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "fee_type", nullable = false, updatable = false, length = 20)
    private FeeType feeType;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private LocalDate effectiveFrom;
}
