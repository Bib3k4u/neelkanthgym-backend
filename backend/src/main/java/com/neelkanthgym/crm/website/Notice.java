package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An announcement shown on the public website while it is published and within its dates. */
@Entity
@Table(name = "notice")
@Getter
@Setter
@NoArgsConstructor
public class Notice extends BaseEntity {

    /** Null means every branch. */
    @Column(name = "location_id")
    private UUID locationId;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 1000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NoticeKind kind = NoticeKind.INFO;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    /** Last day it is shown; null means until someone removes it. */
    @Column(name = "ends_on")
    private LocalDate endsOn;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "published_by")
    private UUID publishedBy;
}
