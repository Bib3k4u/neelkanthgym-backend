package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A membership product in the catalog (e.g. "Quarterly", 3 months). Price and availability are
 * per branch. The duration never changes once created: create a new plan instead.
 */
@Entity
@Table(name = "plan")
@Getter
@Setter
@NoArgsConstructor
public class Plan extends BaseEntity {

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "duration_months", nullable = false, updatable = false)
    private int durationMonths;

    @Column(length = 500)
    private String description;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    /** Archived plans cannot be sold; existing memberships are unaffected. */
    @Column(nullable = false)
    private boolean active = true;
}
