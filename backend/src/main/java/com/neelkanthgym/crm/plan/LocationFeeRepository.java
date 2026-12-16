package com.neelkanthgym.crm.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationFeeRepository extends JpaRepository<LocationFee, UUID> {

    Optional<LocationFee> findByLocationIdAndFeeTypeAndEffectiveFrom(UUID locationId, FeeType type, LocalDate effectiveFrom);

    List<LocationFee> findAllByLocationId(UUID locationId);
}
