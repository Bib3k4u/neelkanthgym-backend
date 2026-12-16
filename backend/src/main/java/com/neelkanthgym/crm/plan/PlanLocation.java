package com.neelkanthgym.crm.plan;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Whether a plan is offered at a branch. */
@Entity
@Table(name = "plan_location")
@Getter
@Setter
@NoArgsConstructor
public class PlanLocation extends BaseEntity {

    @Column(name = "plan_id", nullable = false, updatable = false)
    private UUID planId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(nullable = false)
    private boolean available = true;
}
