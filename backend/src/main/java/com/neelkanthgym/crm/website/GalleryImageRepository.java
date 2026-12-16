package com.neelkanthgym.crm.website;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GalleryImageRepository extends JpaRepository<GalleryImage, UUID> {

    boolean existsByPublicId(String publicId);

    List<GalleryImage> findAllByOrderByPositionAscCreatedAtAsc();

    List<GalleryImage> findAllByPublishedTrueOrderByPositionAscCreatedAtAsc();

    List<GalleryImage> findAllByIdIn(Collection<UUID> ids);

    @Query("select coalesce(max(g.position), 0) from GalleryImage g")
    int maxPosition();
}
