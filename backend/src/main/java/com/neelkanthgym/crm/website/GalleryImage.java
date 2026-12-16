package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One photo in the website gallery. The file lives on Cloudinary; this row is its place, caption and visibility. */
@Entity
@Table(name = "gallery_image")
@Getter
@Setter
@NoArgsConstructor
public class GalleryImage extends BaseEntity {

    @Column(name = "public_id", nullable = false, length = 200, updatable = false)
    private String publicId;

    private Integer width;

    private Integer height;

    private Long bytes;

    @Column(length = 10)
    private String format;

    @Column(length = 200)
    private String caption;

    @Column(name = "alt_text", length = 200)
    private String altText;

    /** Null means every branch. */
    @Column(name = "location_id")
    private UUID locationId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean published = true;
}
