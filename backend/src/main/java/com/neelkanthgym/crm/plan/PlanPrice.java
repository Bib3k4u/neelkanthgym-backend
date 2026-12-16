package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One price version of a plan at a branch, in paise (GST-inclusive), from a date onwards. */
@Entity
@Table(name = "plan_price")
@Getter
@Setter
@NoArgsConstructor
public class PlanPrice extends BaseEntity {

    @Column(name = "plan_id", nullable = false, updatable = false)
    private UUID planId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private LocalDate effectiveFrom;
}
