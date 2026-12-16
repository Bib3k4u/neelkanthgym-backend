package com.neelkanthgym.crm.location;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    java.util.Optional<Location> findByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    List<Location> findAllByOrderByNameAsc();

    List<Location> findAllByIdInOrderByNameAsc(Collection<UUID> ids);

    List<Location> findAllByIdInAndActiveTrue(Collection<UUID> ids);
}
