package com.neelkanthgym.crm.plan;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanLocationRepository extends JpaRepository<PlanLocation, UUID> {

    Optional<PlanLocation> findByPlanIdAndLocationId(UUID planId, UUID locationId);

    List<PlanLocation> findAllByPlanIdIn(Collection<UUID> planIds);

    List<PlanLocation> findAllByLocationId(UUID locationId);
}
