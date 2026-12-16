package com.neelkanthgym.crm.plan;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, UUID> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    List<Plan> findAllByOrderByDisplayOrderAscNameAsc();

    List<Plan> findAllByActiveTrueOrderByDisplayOrderAscNameAsc();
}
