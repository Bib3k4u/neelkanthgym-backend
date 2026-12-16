package com.neelkanthgym.crm.website;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoticeRepository extends JpaRepository<Notice, UUID> {

    @Query("""
            select n from Notice n
            where (:all = true or n.locationId is null or n.locationId in :locationIds)
            order by n.startsOn desc, n.createdAt desc
            """)
    List<Notice> findVisible(@Param("all") boolean all, @Param("locationIds") Collection<UUID> locationIds);

    @Query("""
            select n from Notice n
            where n.published = true and n.startsOn <= :today and (n.endsOn is null or n.endsOn >= :today)
            order by n.startsOn desc, n.createdAt desc
            """)
    List<Notice> findLive(@Param("today") LocalDate today);
}
