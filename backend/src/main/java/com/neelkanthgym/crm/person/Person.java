package com.neelkanthgym.crm.person;

import com.neelkanthgym.crm.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One record for a person's whole life at the gym: enquiry, trial, member. The stage moves over
 * time; whether a member is currently active or expired is worked out from memberships, not stored.
 */
@Entity
@Table(name = "person")
@Getter
@Setter
@NoArgsConstructor
public class Person extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    /** E.164, unique across every location. */
    @Column(nullable = false, length = 16)
    private String phone;

    @Column(length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Gender gender;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 300)
    private String address;

    @Column(name = "emergency_contact_name", length = 120)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 16)
    private String emergencyContactPhone;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PersonStage stage;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private LeadSource source;

    @Column(name = "partner_name", length = 120)
    private String partnerName;

    @Column(name = "assigned_trainer_id")
    private UUID assignedTrainerId;

    @Column(name = "whatsapp_consent", nullable = false)
    private boolean whatsappConsent;

    @Column(length = 2000)
    private String notes;

    /** First day as a member. Set when the first membership starts (or on import). */
    @Column(name = "joined_on")
    private LocalDate joinedOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "follow_up_status", length = 20)
    private FollowUpStatus followUpStatus;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    /** Last day of the latest paid membership (a snapshot, kept in step by the membership module). */
    @Column(name = "paid_until")
    private LocalDate paidUntil;

    @Column(name = "current_plan_id")
    private UUID currentPlanId;

    @Column(name = "current_plan_name", length = 80)
    private String currentPlanName;

    /** Set when the person was created by a bulk import, so the whole import can be rolled back. */
    @Column(name = "import_batch_id", updatable = false)
    private UUID importBatchId;
}
