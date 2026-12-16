package com.neelkanthgym.crm.plan;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanPriceRepository extends JpaRepository<PlanPrice, UUID> {

    Optional<PlanPrice> findByPlanIdAndLocationIdAndEffectiveFrom(UUID planId, UUID locationId, LocalDate effectiveFrom);

    List<PlanPrice> findAllByPlanIdInAndLocationIdIn(Collection<UUID> planIds, Collection<UUID> locationIds);

    List<PlanPrice> findAllByLocationId(UUID locationId);

    boolean existsByPlanIdAndLocationId(UUID planId, UUID locationId);

    List<PlanPrice> findAllByPlanIdAndLocationIdOrderByEffectiveFromDesc(UUID planId, UUID locationId);
}
