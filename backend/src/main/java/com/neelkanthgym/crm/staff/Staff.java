package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.Role;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.SQLRestriction;

/**
 * A person who works at the gym. Not everyone with a staff record can log in
 * ({@code loginEnabled}); a trainer may exist only to be shown on the website or assigned members.
 */
@Entity
@Table(name = "staff")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@NoArgsConstructor
public class Staff extends BaseEntity {

    @Column(nullable = false, length = 32)
    private String username;

    /** E.164, unique among live staff. Empty for people who only appear on the website. */
    @Column(length = 16)
    private String phone;

    /** The gym's owner, shown as such on the website. At most one person; independent of the SuperAdmin role. */
    @Column(name = "is_owner", nullable = false)
    private boolean owner;

    /** Also the Google account used to sign in. Optional unless login is enabled. */
    @Column(length = 254)
    private String email;

    @Column(name = "full_name", length = 120)
    private String fullName;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "photo_public_id", length = 200)
    private String photoPublicId;

    @Column(length = 1000)
    private String bio;

    /** Shown in the "Our team" section of the public website. */
    @Column(name = "show_on_website", nullable = false)
    private boolean showOnWebsite;

    /** What the website calls them (for example "Founder" or "Head Trainer"). */
    @Column(name = "website_title", length = 80)
    private String websiteTitle;

    @Column(name = "website_order", nullable = false)
    private int websiteOrder = 100;

    @Column(name = "login_enabled", nullable = false)
    private boolean loginEnabled;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @ElementCollection
    @CollectionTable(name = "staff_role", joinColumns = @JoinColumn(name = "staff_id"))
    @Column(name = "role", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @BatchSize(size = 50)
    private Set<Role> roles = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "staff_location", joinColumns = @JoinColumn(name = "staff_id"))
    @Column(name = "location_id", nullable = false)
    @BatchSize(size = 50)
    private Set<UUID> locationIds = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "staff_permission_override", joinColumns = @JoinColumn(name = "staff_id"))
    @MapKeyColumn(name = "permission", length = 40)
    @MapKeyEnumerated(EnumType.STRING)
    @Column(name = "granted", nullable = false)
    @BatchSize(size = 50)
    private Map<Permission, Boolean> permissionOverrides = new HashMap<>();

    /** A person counts as a working SuperAdmin only while they are active and able to sign in. */
    public boolean isActiveSuperAdmin() {
        return active && loginEnabled && roles.contains(Role.SUPER_ADMIN);
    }

    public boolean canSignIn() {
        return active && loginEnabled && email != null;
    }
}
