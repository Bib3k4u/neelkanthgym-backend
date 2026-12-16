package com.neelkanthgym.crm.membership;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    List<Membership> findAllByPersonIdOrderByStartDateDescIdDesc(UUID personId);

    List<Membership> findAllByPersonIdAndStatusOrderByStartDateAsc(UUID personId, MembershipStatus status);

    @Query("select max(m.endDate) from Membership m where m.personId = :personId and m.status = com.neelkanthgym.crm.membership.MembershipStatus.ACTIVE")
    Optional<LocalDate> latestEnd(UUID personId);

    boolean existsByPersonIdAndStatus(UUID personId, MembershipStatus status);
}
