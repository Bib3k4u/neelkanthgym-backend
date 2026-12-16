package com.neelkanthgym.crm.location;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A physical gym branch. Everything operational (members, payments, notices) belongs to one. */
@Entity
@Table(name = "location")
@Getter
@Setter
@NoArgsConstructor
public class Location extends BaseEntity {

    @Column(nullable = false, length = 120)
    private String name;

    /** Short immutable code used in receipt numbers, e.g. LNX. */
    @Column(nullable = false, length = 8, updatable = false)
    private String code;

    @Column(name = "address_line", nullable = false, length = 300)
    private String addressLine;

    @Column(nullable = false, length = 80)
    private String country = "India";

    @Column(length = 80)
    private String city;

    @Column(length = 80)
    private String state;

    @Column(length = 10)
    private String pincode;

    @Column(length = 20)
    private String phone;

    @Column(name = "whatsapp_number", length = 20)
    private String whatsappNumber;

    @Column(length = 254)
    private String email;

    @Column(name = "map_link", length = 500)
    private String mapLink;

    @Column(name = "map_embed_url", length = 500)
    private String mapEmbedUrl;

    @Column(nullable = false)
    private boolean active = true;
}
