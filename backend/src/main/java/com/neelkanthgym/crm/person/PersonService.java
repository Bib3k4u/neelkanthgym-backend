package com.neelkanthgym.crm.person;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.common.util.PhoneNumbers;
import com.neelkanthgym.crm.common.web.PageResponse;
import com.neelkanthgym.crm.common.web.Paging;
import com.neelkanthgym.crm.location.LocationService;
import com.neelkanthgym.crm.person.PersonDtos.CreatePersonRequest;
import com.neelkanthgym.crm.person.PersonDtos.FollowUpRequest;
import com.neelkanthgym.crm.person.PersonDtos.NoteRequest;
import com.neelkanthgym.crm.person.PersonDtos.PersonDetail;
import com.neelkanthgym.crm.person.PersonDtos.PersonSummary;
import com.neelkanthgym.crm.person.PersonDtos.PhoneLookup;
import com.neelkanthgym.crm.person.PersonDtos.StageRequest;
import com.neelkanthgym.crm.person.PersonDtos.TransferRequest;
import com.neelkanthgym.crm.person.PersonDtos.TrialRequest;
import com.neelkanthgym.crm.person.PersonDtos.UpdatePersonRequest;
import com.neelkanthgym.crm.plan.FeeType;
import com.neelkanthgym.crm.plan.PricingService;
import com.neelkanthgym.crm.security.AccessPolicy;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.StaffPrincipal;
import com.neelkanthgym.crm.staff.StaffDirectory;
import com.neelkanthgym.crm.staff.StaffDirectory.StaffRef;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leads, trials and members. Permissions say what kind of thing a caller may do; this class decides
 * which people they may see (their locations, and for trainers only people assigned to them).
 */
@Service
@RequiredArgsConstructor
public class PersonService {

    private static final String ENTITY = "PERSON";
    private static final int MAX_TRIAL_DAYS_AHEAD = 60;
    private static final int MAX_TRIAL_DAYS_BACK = 365;

    public enum Sort_ { RECENT, NAME, FOLLOW_UP, EXPIRY, EXPIRY_DESC }

    private final PersonRepository repository;
    private final PersonActivityStore activity;
    private final LocationService locations;
    private final StaffDirectory staff;
    private final PricingService pricing;
    private final CurrentUser currentUser;
    private final AccessPolicy access;
    private final AuditService audit;
    private final BusinessClock clock;
    private final org.springframework.context.ApplicationEventPublisher events;

    // ================================================================== read

    @Transactional(readOnly = true)
    public PageResponse<PersonSummary> search(String q, UUID locationId, PersonStage stage, UUID trainerId,
            LeadSource source, Boolean followUpDue, MembershipStanding standing, LocalDate expiryFrom, LocalDate expiryTo,
            UUID planId, Sort_ sort, Integer page, Integer size) {
        StaffPrincipal me = currentUser.require();
        UUID onlyAssigned = me.has(Permission.MEMBER_VIEW) ? null : me.id();
        if (onlyAssigned != null && !me.has(Permission.MEMBER_VIEW_ASSIGNED)) {
            throw ApiException.forbidden("You do not have permission to view members");
        }
        Set<UUID> scope = me.isSuperAdmin() ? null : me.locationIds();
        LocalDate dueBy = Boolean.TRUE.equals(followUpDue) ? clock.today() : null;
        Page<Person> result = repository.findAll(
                PersonSpecifications.filter(q, locationId, stage, trainerId, source, dueBy, scope, onlyAssigned,
                        standing, expiryFrom, expiryTo, planId, clock.today()),
                Paging.of(page, size, sortFor(sort)));
        Map<UUID, String> trainers = staff.displayNames(
                result.getContent().stream().map(Person::getAssignedTrainerId).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet()));
        return PageResponse.of(result, p -> summary(p, trainers));
    }

    @Transactional(readOnly = true)
    public PersonDetail get(UUID id) {
        return detail(loadVisible(id));
    }

    /** Does this phone number already belong to someone? Used by the add form before submitting. */
    @Transactional(readOnly = true)
    public PhoneLookup lookupByPhone(String rawPhone) {
        String phone = PhoneNumbers.normalize(rawPhone);
        return repository.findByPhone(phone)
                .map(p -> new PhoneLookup(true, canView(p) ? summary(p, staff.displayNames(trainerIds(p))) : null))
                .orElse(new PhoneLookup(false, null));
    }

    @Transactional(readOnly = true)
    public List<StaffRef> trainerOptions(UUID locationId) {
        access.requireLocation(locationId);
        return staff.trainersAt(locationId);
    }

    // ================================================================ create

    @Transactional
    public PersonDetail create(CreatePersonRequest req) {
        StaffPrincipal me = currentUser.require();
        PersonStage stage = req.stage() == null ? PersonStage.LEAD : req.stage();
        if (stage != PersonStage.LEAD && stage != PersonStage.MEMBER) {
            throw ApiException.rule("A new person starts as a lead or a member. Record a trial visit to make them a trial");
        }
        if (stage == PersonStage.MEMBER) {
            access.requirePermission(Permission.MEMBER_CREATE);
        } else if (!me.has(Permission.LEAD_MANAGE) && !me.has(Permission.MEMBER_CREATE)) {
            throw ApiException.forbidden("You do not have permission to do this");
        }
        access.requireLocation(req.locationId());
        locations.requireActiveLocations(Set.of(req.locationId()));

        String phone = PhoneNumbers.normalize(req.phone());
        assertPhoneFree(phone, null);

        Person p = new Person();
        p.setPhone(phone);
        p.setLocationId(req.locationId());
        p.setStage(stage);
        applyDetails(p, req.fullName(), req.email(), req.gender(), req.dateOfBirth(), req.address(),
                req.emergencyContactName(), req.emergencyContactPhone(), req.photoUrl(), req.source(),
                req.partnerName(), req.assignedTrainerId(), req.whatsappConsent(), req.notes());
        if (stage == PersonStage.MEMBER) {
            p.setJoinedOn(clock.today());
        } else {
            p.setFollowUpStatus(FollowUpStatus.NEW);
            p.setFollowUpDate(checkedFollowUpDate(req.followUpDate()));
        }
        repository.saveAndFlush(p);
        audit.record("PERSON_CREATED", ENTITY, p.getId(), p.getLocationId(), null, snapshot(p));
        return detail(p);
    }

    // ================================================================ update

    @Transactional
    public PersonDetail update(UUID id, UpdatePersonRequest req) {
        Person p = loadVisible(id);
        requireEditRights(p);
        String phone = PhoneNumbers.normalize(req.phone());
        assertPhoneFree(phone, id);
        Map<String, Object> before = snapshot(p);
        p.setPhone(phone);
        applyDetails(p, req.fullName(), req.email(), req.gender(), req.dateOfBirth(), req.address(),
                req.emergencyContactName(), req.emergencyContactPhone(), req.photoUrl(), req.source(),
                req.partnerName(), req.assignedTrainerId(), req.whatsappConsent(), req.notes());
        repository.saveAndFlush(p);
        audit.record("PERSON_UPDATED", ENTITY, id, p.getLocationId(), before, snapshot(p));
        return detail(p);
    }

    // ================================================================ delete

    /**
     * Permanently removes a person and everything recorded about them (notes, visits, transfers, memberships).
     * Refused while they have receipted payments: those are the books and must stay (mark the person inactive
     * instead). Payments that came from a bulk import carry no receipt and go with them. The audit trail keeps a snapshot.
     */
    @Transactional
    public void delete(UUID id) {
        Person p = loadVisible(id);
        Map<String, Object> before = snapshot(p);
        events.publishEvent(new PersonDeletionEvent(id));
        repository.delete(p);
        repository.flush();
        audit.record("PERSON_DELETED", ENTITY, id, p.getLocationId(), before, null);
    }

    @Transactional
    public PersonDetail setFollowUp(UUID id, FollowUpRequest req) {
        Person p = loadVisible(id);
        requireEditRights(p);
        requireOpenEnquiry(p, "Follow-ups are for leads and trials");
        Map<String, Object> before = snapshot(p);
        p.setFollowUpStatus(req.status());
        p.setFollowUpDate(checkedFollowUpDate(req.date()));
        repository.saveAndFlush(p);
        audit.record("PERSON_FOLLOW_UP", ENTITY, id, p.getLocationId(), before, snapshot(p));
        return detail(p);
    }

    @Transactional
    public PersonDetail recordTrial(UUID id, TrialRequest req) {
        Person p = loadVisible(id);
        requireLeadRights();
        requireOpenEnquiry(p, "Trial visits are recorded for leads and trials");
        LocalDate today = clock.today();
        if (req.visitDate().isAfter(today.plusDays(MAX_TRIAL_DAYS_AHEAD)) || req.visitDate().isBefore(today.minusDays(MAX_TRIAL_DAYS_BACK))) {
            throw ApiException.rule("Choose a visit date within the last year or the next " + MAX_TRIAL_DAYS_AHEAD + " days");
        }
        long fee = 0;
        PaymentMode mode = null;
        if (req.type() == TrialType.DAY_PASS) {
            fee = req.feePaise() != null ? req.feePaise() : pricing.feeAt(p.getLocationId(), FeeType.DAY_PASS, today);
            if (fee > 0) {
                if (req.paymentMode() == null) {
                    throw ApiException.rule("Choose how the day pass fee was paid");
                }
                mode = req.paymentMode();
            }
        }
        Map<String, Object> before = snapshot(p);
        UUID trialId = activity.addTrial(id, p.getLocationId(), req.visitDate(), req.type(), fee, mode, blankToNull(req.notes()), currentUser.idOrNull());
        if (fee > 0) {
            events.publishEvent(new TrialFeeCollectedEvent(id, p.getLocationId(), trialId, fee, mode, currentUser.idOrNull()));
        }
        if (p.getStage() == PersonStage.LEAD) {
            p.setStage(PersonStage.TRIAL);
        }
        if (p.getFollowUpStatus() == null || p.getFollowUpStatus() == FollowUpStatus.NEW) {
            p.setFollowUpStatus(FollowUpStatus.CONTACTED);
        }
        repository.saveAndFlush(p);
        audit.record("PERSON_TRIAL_RECORDED", ENTITY, id, p.getLocationId(), before, snapshot(p));
        return detail(p);
    }

    @Transactional
    public PersonDetail changeStage(UUID id, StageRequest req) {
        Person p = loadVisible(id);
        access.requirePermission(Permission.MEMBER_UPDATE);
        PersonStage from = p.getStage();
        PersonStage to = req.stage();
        boolean allowed = switch (to) {
            case INACTIVE -> from != PersonStage.INACTIVE;
            case MEMBER -> from != PersonStage.MEMBER;
            case LEAD -> from == PersonStage.INACTIVE;
            case TRIAL -> false;
        };
        if (!allowed) {
            throw ApiException.rule("A " + from.name().toLowerCase() + " cannot be changed to " + to.name().toLowerCase()
                    + (to == PersonStage.TRIAL ? ". Record a trial visit instead" : ""));
        }
        Map<String, Object> before = snapshot(p);
        p.setStage(to);
        if (to == PersonStage.MEMBER) {
            if (p.getJoinedOn() == null) {
                p.setJoinedOn(clock.today());
            }
            p.setFollowUpStatus(FollowUpStatus.JOINED);
            p.setFollowUpDate(null);
        } else if (to == PersonStage.LEAD) {
            p.setFollowUpStatus(FollowUpStatus.NEW);
        }
        repository.saveAndFlush(p);
        audit.record("PERSON_STAGE_CHANGED", ENTITY, id, p.getLocationId(), before, snapshot(p));
        return detail(p);
    }

    @Transactional
    public PersonDetail transfer(UUID id, TransferRequest req) {
        Person p = loadVisible(id);
        UUID from = p.getLocationId();
        UUID to = req.toLocationId();
        access.requireLocation(from);
        if (from.equals(to)) {
            throw ApiException.rule("They are already at that location");
        }
        locations.requireActiveLocations(Set.of(to));
        Map<String, Object> before = snapshot(p);
        p.setLocationId(to);
        // A trainer belongs to one branch's roster; the assignment does not follow the person.
        if (p.getAssignedTrainerId() != null && !staff.isActiveTrainerAt(p.getAssignedTrainerId(), to)) {
            p.setAssignedTrainerId(null);
        }
        repository.saveAndFlush(p);
        activity.addTransfer(id, from, to, blankToNull(req.reason()), currentUser.idOrNull());
        audit.record("PERSON_TRANSFERRED", ENTITY, id, to, before, snapshot(p));
        return detail(p);
    }

    @Transactional
    public PersonDetail addNote(UUID id, NoteRequest req) {
        Person p = loadVisible(id);
        requireEditRights(p);
        activity.addNote(id, req.body().trim(), currentUser.idOrNull());
        audit.record("PERSON_NOTE_ADDED", ENTITY, id, p.getLocationId(), null, null);
        return detail(p);
    }

    // ============================================ used by the membership and import modules

    /** The person, if the caller may see them (same rule as the profile page); otherwise "not found". */
    @Transactional(readOnly = true)
    public Person requireVisible(UUID id) {
        return loadVisible(id);
    }

    /**
     * Keeps the member list in step with memberships. {@code paidUntil} is the end of the latest live membership
     * (null when none); {@code firstStart} is the start of the earliest one. Having a membership makes someone a member.
     */
    @Transactional
    public void syncMembership(UUID personId, LocalDate paidUntil, UUID planId, String planName, LocalDate firstStart) {
        Person p = repository.findById(personId).orElseThrow(() -> ApiException.notFound("Person"));
        p.setPaidUntil(paidUntil);
        p.setCurrentPlanId(planId);
        p.setCurrentPlanName(planName);
        if (firstStart != null) {
            p.setJoinedOn(firstStart);
            if (p.getStage() != PersonStage.MEMBER) {
                p.setStage(PersonStage.MEMBER);
                p.setFollowUpStatus(FollowUpStatus.JOINED);
                p.setFollowUpDate(null);
            }
        }
        repository.saveAndFlush(p);
    }

    /** Which of these (already normalised) phone numbers belong to someone, and to whom? Used by the import dry run. */
    @Transactional(readOnly = true)
    public Map<String, String> peopleByPhone(java.util.Collection<String> phones) {
        Map<String, String> found = new java.util.HashMap<>();
        if (!phones.isEmpty()) {
            repository.findAllByPhoneIn(phones).forEach(p -> found.put(p.getPhone(), p.getFullName()));
        }
        return found;
    }

    /** A member created by a bulk import: only name and phone are known; the rest is filled in later. */
    @Transactional
    public Person createForImport(String fullName, String phone, UUID locationId, UUID batchId) {
        Person p = new Person();
        p.setFullName(fullName.trim().replaceAll("\\s+", " "));
        p.setPhone(phone);
        p.setLocationId(locationId);
        p.setStage(PersonStage.MEMBER);
        p.setFollowUpStatus(FollowUpStatus.JOINED);
        p.setImportBatchId(batchId);
        return repository.saveAndFlush(p);
    }

    // ================================================================ helpers

    private Person loadVisible(UUID id) {
        Person p = repository.findById(id).orElseThrow(() -> ApiException.notFound("Person"));
        if (!canView(p)) {
            // Same answer as "does not exist", so ids cannot be probed across locations.
            throw ApiException.notFound("Person");
        }
        return p;
    }

    private boolean canView(Person p) {
        StaffPrincipal me = currentUser.require();
        if (!me.canAccessLocation(p.getLocationId())) {
            return false;
        }
        return me.has(Permission.MEMBER_VIEW)
                || (me.has(Permission.MEMBER_VIEW_ASSIGNED) && me.id().equals(p.getAssignedTrainerId()));
    }

    /** Leads and trials are managed with LEAD_MANAGE; members with MEMBER_UPDATE. Either permission covers both. */
    private void requireEditRights(Person p) {
        StaffPrincipal me = currentUser.require();
        boolean enquiry = p.getStage() == PersonStage.LEAD || p.getStage() == PersonStage.TRIAL;
        if (!me.has(Permission.MEMBER_UPDATE) && !(enquiry && me.has(Permission.LEAD_MANAGE))) {
            throw ApiException.forbidden("You do not have permission to do this");
        }
    }

    private void requireLeadRights() {
        StaffPrincipal me = currentUser.require();
        if (!me.has(Permission.LEAD_MANAGE) && !me.has(Permission.MEMBER_UPDATE)) {
            throw ApiException.forbidden("You do not have permission to do this");
        }
    }

    private static void requireOpenEnquiry(Person p, String message) {
        if (p.getStage() != PersonStage.LEAD && p.getStage() != PersonStage.TRIAL) {
            throw ApiException.rule(message);
        }
    }

    private void assertPhoneFree(String phone, UUID selfId) {
        repository.findByPhone(phone).filter(existing -> !existing.getId().equals(selfId)).ifPresent(existing -> {
            throw ApiException.duplicate(canView(existing)
                    ? "This phone number already belongs to " + existing.getFullName()
                    : "This phone number already belongs to someone at another location");
        });
    }

    private LocalDate checkedFollowUpDate(LocalDate date) {
        if (date != null && date.isBefore(clock.today())) {
            throw ApiException.rule("The follow-up date cannot be in the past");
        }
        return date;
    }

    private void applyDetails(Person p, String fullName, String email, Gender gender, LocalDate dob, String address,
            String emergencyName, String emergencyPhone, String photoUrl, LeadSource source, String partnerName,
            UUID trainerId, Boolean consent, String notes) {
        p.setFullName(fullName.trim().replaceAll("\\s+", " "));
        p.setEmail(email == null || email.isBlank() ? null : email.trim().toLowerCase());
        p.setGender(gender);
        p.setDateOfBirth(dob);
        p.setAddress(blankToNull(address));
        p.setEmergencyContactName(blankToNull(emergencyName));
        p.setEmergencyContactPhone(emergencyPhone == null || emergencyPhone.isBlank() ? null : PhoneNumbers.normalize(emergencyPhone));
        p.setPhotoUrl(blankToNull(photoUrl));
        p.setSource(source);
        p.setPartnerName(source == LeadSource.PARTNER ? blankToNull(partnerName) : null);
        if (trainerId != null && !trainerId.equals(p.getAssignedTrainerId()) && !staff.isActiveTrainerAt(trainerId, p.getLocationId())) {
            throw ApiException.rule("Choose an active trainer who works at this location");
        }
        p.setAssignedTrainerId(trainerId);
        p.setWhatsappConsent(Boolean.TRUE.equals(consent));
        p.setNotes(blankToNull(notes));
    }

    private static org.springframework.data.domain.Sort sortFor(Sort_ sort) {
        Sort_ s = sort == null ? Sort_.RECENT : sort;
        return switch (s) {
            case NAME -> org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.asc("fullName").ignoreCase(), org.springframework.data.domain.Sort.Order.asc("id"));
            case FOLLOW_UP -> org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.asc("followUpDate").nullsLast(), org.springframework.data.domain.Sort.Order.asc("id"));
            case EXPIRY -> org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.asc("paidUntil").nullsLast(), org.springframework.data.domain.Sort.Order.asc("id"));
            case EXPIRY_DESC -> org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("paidUntil").nullsLast(), org.springframework.data.domain.Sort.Order.asc("id"));
            case RECENT -> org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("createdAt"), org.springframework.data.domain.Sort.Order.desc("id"));
        };
    }

    private static Set<UUID> trainerIds(Person p) {
        Set<UUID> ids = new HashSet<>();
        if (p.getAssignedTrainerId() != null) {
            ids.add(p.getAssignedTrainerId());
        }
        return ids;
    }

    private PersonSummary summary(Person p, Map<UUID, String> trainerNames) {
        return new PersonSummary(p.getId(), p.getFullName(), p.getPhone(), p.getStage(), p.getLocationId(), p.getSource(),
                p.getAssignedTrainerId(), trainerNames.get(p.getAssignedTrainerId()), p.getFollowUpStatus(),
                p.getFollowUpDate(), p.getJoinedOn(), p.getCreatedAt(), p.getPaidUntil(), p.getCurrentPlanName(),
                standing(p), daysLeft(p));
    }

    private MembershipStanding standing(Person p) {
        if (p.getPaidUntil() == null) {
            return MembershipStanding.NONE;
        }
        return p.getPaidUntil().isBefore(clock.today()) ? MembershipStanding.EXPIRED : MembershipStanding.ACTIVE;
    }

    /** Days until the paid period ends (negative once expired); null when there never was a membership. */
    private Long daysLeft(Person p) {
        return p.getPaidUntil() == null ? null : java.time.temporal.ChronoUnit.DAYS.between(clock.today(), p.getPaidUntil());
    }

    private PersonDetail detail(Person p) {
        String trainer = p.getAssignedTrainerId() == null ? null : staff.displayNames(trainerIds(p)).get(p.getAssignedTrainerId());
        return new PersonDetail(p.getId(), p.getFullName(), p.getPhone(), p.getEmail(), p.getGender(), p.getDateOfBirth(),
                p.getAddress(), p.getEmergencyContactName(), p.getEmergencyContactPhone(), p.getPhotoUrl(),
                p.getLocationId(), p.getStage(), p.getSource(), p.getPartnerName(), p.getAssignedTrainerId(), trainer,
                p.isWhatsappConsent(), p.getNotes(), p.getJoinedOn(), p.getFollowUpStatus(), p.getFollowUpDate(),
                p.getPaidUntil(), p.getCurrentPlanName(), standing(p), daysLeft(p),
                p.getCreatedAt(), p.getUpdatedAt(), p.getVersion(), activity.trials(p.getId()),
                activity.transfers(p.getId()), activity.notes(p.getId()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Map<String, Object> snapshot(Person p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fullName", p.getFullName());
        m.put("phone", p.getPhone());
        m.put("stage", p.getStage());
        m.put("locationId", p.getLocationId());
        m.put("assignedTrainerId", p.getAssignedTrainerId());
        m.put("source", p.getSource());
        m.put("followUpStatus", p.getFollowUpStatus());
        m.put("followUpDate", p.getFollowUpDate());
        return m;
    }
}
