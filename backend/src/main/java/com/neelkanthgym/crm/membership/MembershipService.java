package com.neelkanthgym.crm.membership;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.location.LocationService;
import com.neelkanthgym.crm.membership.MembershipDtos.ExtendRequest;
import com.neelkanthgym.crm.membership.MembershipDtos.MembershipView;
import com.neelkanthgym.crm.membership.MembershipDtos.Phase;
import com.neelkanthgym.crm.membership.MembershipDtos.SaleQuote;
import com.neelkanthgym.crm.membership.MembershipDtos.SaleResult;
import com.neelkanthgym.crm.membership.MembershipDtos.SellRequest;
import com.neelkanthgym.crm.payment.Payment;
import com.neelkanthgym.crm.payment.PaymentService;
import com.neelkanthgym.crm.payment.PaymentType;
import com.neelkanthgym.crm.payment.PaymentVoidedEvent;
import com.neelkanthgym.crm.person.Person;
import com.neelkanthgym.crm.person.PersonService;
import com.neelkanthgym.crm.plan.FeeType;
import com.neelkanthgym.crm.plan.PlanDtos.OfferedPlan;
import com.neelkanthgym.crm.plan.PricingService;
import com.neelkanthgym.crm.security.AccessPolicy;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.StaffPrincipal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sells, renews and extends memberships. A sale and its payment are one transaction, so there is never a
 * membership without a recorded payment. The person's row is locked while a sale is worked out, so two
 * counters cannot sell overlapping memberships to the same person.
 */
@Service
@RequiredArgsConstructor
public class MembershipService {

    /** Location Admins may discount up to this share of the list price; above it a SuperAdmin must do the sale. */
    static final int ADMIN_MAX_DISCOUNT_PERCENT = 5;
    private static final int MAX_BACKDATE_DAYS = 366;
    private static final int MAX_FUTURE_DAYS = 366;

    private final MembershipRepository repository;
    private final PersonService persons;
    private final PricingService pricing;
    private final PaymentService payments;
    private final LocationService locations;
    private final AccessPolicy access;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final BusinessClock clock;
    private final JdbcClient jdbc;

    // ================================================================= preview

    @Transactional(readOnly = true)
    public SaleQuote quote(UUID personId, UUID planId, LocalDate requestedStart) {
        Person person = persons.requireVisible(personId);
        return buildQuote(person, planId, requestedStart);
    }

    private SaleQuote buildQuote(Person person, UUID planId, LocalDate requestedStart) {
        LocalDate today = clock.today();
        OfferedPlan offer = pricing.requireOffer(planId, person.getLocationId(), today);
        LocalDate latestEnd = repository.latestEnd(person.getId()).orElse(null);
        LocalDate start = requestedStart == null ? MembershipDates.proposedStart(latestEnd, today) : requestedStart;
        validateStart(start, latestEnd, today);
        boolean first = !repository.existsByPersonIdAndStatus(person.getId(), MembershipStatus.ACTIVE);
        long joining = first ? pricing.feeAt(person.getLocationId(), FeeType.JOINING, today) : 0;
        long maxDiscount = currentUser.require().isSuperAdmin() ? offer.amountPaise() : offer.amountPaise() * ADMIN_MAX_DISCOUNT_PERCENT / 100;
        boolean current = latestEnd != null && !latestEnd.isBefore(today);
        return new SaleQuote(offer.planId(), offer.name(), offer.durationMonths(), start, MembershipDates.endDate(start, offer.durationMonths()),
                offer.amountPaise(), joining, first, maxDiscount, current, latestEnd);
    }

    private static void validateStart(LocalDate start, LocalDate latestEnd, LocalDate today) {
        if (latestEnd != null && !start.isAfter(latestEnd)) {
            throw ApiException.rule("A new membership must start after the current one ends (" + latestEnd.plusDays(1) + " or later)");
        }
        if (start.isBefore(today.minusDays(MAX_BACKDATE_DAYS)) || start.isAfter(today.plusDays(MAX_FUTURE_DAYS))) {
            throw ApiException.rule("Choose a start date within the last year or the next year");
        }
    }

    // ===================================================================== sell

    @Transactional
    public SaleResult sell(UUID personId, SellRequest req) {
        // Lock before reading, so a second sale for the same person waits and then sees the first one.
        lockPerson(personId);
        Person person = persons.requireVisible(personId);
        StaffPrincipal me = currentUser.require();
        locations.requireActiveLocations(Set.of(person.getLocationId()));

        SaleQuote quote = buildQuote(person, req.planId(), req.startDate());
        long discount = req.discountPaise() == null ? 0 : req.discountPaise();
        if (discount > 0) {
            access.requirePermission(Permission.DISCOUNT_APPLY);
            if (req.discountReason() == null || req.discountReason().isBlank()) {
                throw ApiException.rule("Give a reason for the discount");
            }
            if (discount > quote.listPricePaise()) {
                throw ApiException.rule("The discount cannot be more than the plan price");
            }
            if (discount > quote.maxDiscountPaise()) {
                throw ApiException.rule("You can discount up to " + ADMIN_MAX_DISCOUNT_PERCENT
                        + "% of the price. A super admin must make a bigger discount");
            }
        }
        long joining = quote.joiningFeePaise();
        boolean waived = Boolean.TRUE.equals(req.waiveJoiningFee()) && joining > 0;
        if (waived) {
            access.requirePermission(Permission.DISCOUNT_APPLY);
            if (req.joiningFeeWaiverReason() == null || req.joiningFeeWaiverReason().isBlank()) {
                throw ApiException.rule("Give a reason for waiving the joining fee");
            }
            joining = 0;
        }
        long total = quote.listPricePaise() - discount + joining;
        if (req.expectedTotalPaise() != null && req.expectedTotalPaise() != total) {
            throw ApiException.conflict(com.neelkanthgym.crm.common.error.ErrorCode.CONFLICT,
                    "The price changed while you were working. Review the new total and try again");
        }

        Membership m = new Membership();
        m.setPersonId(personId);
        m.setLocationId(person.getLocationId());
        m.setPlanId(quote.planId());
        m.setPlanName(quote.planName());
        m.setDurationMonths(quote.durationMonths());
        m.setStartDate(quote.startDate());
        m.setEndDate(quote.endDate());
        m.setListPricePaise(quote.listPricePaise());
        m.setDiscountPaise(discount);
        m.setDiscountReason(discount > 0 ? req.discountReason().trim() : null);
        m.setJoiningFeePaise(joining);
        m.setJoiningFeeWaiverReason(waived ? req.joiningFeeWaiverReason().trim() : null);
        m.setFinalPaise(total);
        m.setNotes(blankToNull(req.notes()));
        repository.saveAndFlush(m);

        Payment payment = payments.record(new PaymentService.NewPayment(personId, person.getLocationId(), m.getId(),
                PaymentType.MEMBERSHIP, total, req.paymentMode(), req.paymentReference(), me.id(), Instant.now(), null,
                false, true, null));
        refresh(personId);
        audit.record("MEMBERSHIP_SOLD", "PERSON", personId, person.getLocationId(), null, snapshot(m, payment.getReceiptNo()));
        return new SaleResult(view(m, payment.getId(), payment.getReceiptNo(), true), payment.getId(), payment.getReceiptNo(), total);
    }

    // ================================================================== extend

    @Transactional
    public MembershipView extend(UUID membershipId, ExtendRequest req) {
        UUID owner = jdbc.sql("SELECT person_id FROM membership WHERE id = :id").param("id", membershipId)
                .query(UUID.class).optional().orElseThrow(() -> ApiException.notFound("Membership"));
        lockPerson(owner);
        Membership m = repository.findById(membershipId).orElseThrow(() -> ApiException.notFound("Membership"));
        persons.requireVisible(m.getPersonId());
        access.requireLocation(m.getLocationId());
        if (m.getStatus() != MembershipStatus.ACTIVE) {
            throw ApiException.rule("A cancelled membership cannot be extended");
        }
        int days = req.days();
        LocalDate oldEnd = m.getEndDate();
        Map<String, Object> before = Map.of("endDate", oldEnd.toString());
        m.setEndDate(oldEnd.plusDays(days));
        m.setExtendedDays(m.getExtendedDays() + days);
        // memberships queued after this one move along, so nothing overlaps
        for (Membership later : repository.findAllByPersonIdAndStatusOrderByStartDateAsc(m.getPersonId(), MembershipStatus.ACTIVE)) {
            if (later.getStartDate().isAfter(oldEnd)) {
                later.setStartDate(later.getStartDate().plusDays(days));
                later.setEndDate(later.getEndDate().plusDays(days));
            }
        }
        repository.flush();
        jdbc.sql("""
                INSERT INTO membership_extension (id, membership_id, days, reason, old_end_date, new_end_date, created_at, created_by)
                VALUES (:id, :membership, :days, :reason, :old, :new, now(), :by)
                """)
                .param("id", com.neelkanthgym.crm.common.util.UuidV7.next()).param("membership", membershipId)
                .param("days", days).param("reason", req.reason().trim()).param("old", oldEnd).param("new", m.getEndDate())
                .param("by", currentUser.idOrNull()).update();
        refresh(m.getPersonId());
        audit.record("MEMBERSHIP_EXTENDED", "PERSON", m.getPersonId(), m.getLocationId(), before,
                Map.of("endDate", m.getEndDate().toString(), "days", days, "reason", req.reason().trim()));
        return view(m, null, null, currentUser.require().has(Permission.PAYMENT_VIEW));
    }

    // =================================================================== reads

    @Transactional(readOnly = true)
    public List<MembershipView> forPerson(UUID personId) {
        persons.requireVisible(personId);
        boolean money = currentUser.require().has(Permission.PAYMENT_VIEW);
        List<Membership> list = repository.findAllByPersonIdOrderByStartDateDescIdDesc(personId);
        Map<UUID, String[]> receipts = new HashMap<>();
        if (money && !list.isEmpty()) {
            jdbc.sql("""
                    SELECT membership_id, id, receipt_no FROM payment
                    WHERE membership_id IN (:ids) AND reverses_payment_id IS NULL AND type = 'MEMBERSHIP'
                    """)
                    .param("ids", list.stream().map(Membership::getId).toList())
                    .query((rs, n) -> receipts.put(rs.getObject("membership_id", UUID.class),
                            new String[] {rs.getString("id"), rs.getString("receipt_no")}))
                    .list();
        }
        return list.stream().map(m -> {
            String[] r = receipts.get(m.getId());
            return view(m, r == null ? null : UUID.fromString(r[0]), r == null ? null : r[1], money);
        }).toList();
    }

    // ================================================== bulk import (legacy rows)

    public record ImportedMembership(UUID personId, UUID locationId, UUID planId, String planName, int durationMonths,
            LocalDate startDate, long amountPaise, boolean amountKnown, com.neelkanthgym.crm.person.PaymentMode mode,
            UUID collectedBy, UUID batchId) {
    }

    /** History being entered late: no receipt number, no joining fee, flagged legacy. Dates may be in the past. */
    @Transactional
    public UUID createImported(ImportedMembership in) {
        Membership m = new Membership();
        m.setPersonId(in.personId());
        m.setLocationId(in.locationId());
        m.setPlanId(in.planId());
        m.setPlanName(in.planName());
        m.setDurationMonths(in.durationMonths());
        m.setStartDate(in.startDate());
        m.setEndDate(MembershipDates.endDate(in.startDate(), in.durationMonths()));
        m.setListPricePaise(in.amountPaise());
        m.setFinalPaise(in.amountPaise());
        m.setLegacy(true);
        m.setImportBatchId(in.batchId());
        repository.saveAndFlush(m);
        payments.record(new PaymentService.NewPayment(in.personId(), in.locationId(), m.getId(), PaymentType.MEMBERSHIP,
                in.amountPaise(), in.mode(), null, in.collectedBy(), in.startDate().atTime(12, 0).atZone(clock.zone()).toInstant(),
                "Imported", true, in.amountKnown(), in.batchId()));
        refresh(in.personId());
        return m.getId();
    }

    // ================================================================ events

    /** Voiding the payment of a membership cancels that membership. */
    @EventListener
    void onPaymentVoided(PaymentVoidedEvent event) {
        if (event.type() != PaymentType.MEMBERSHIP || event.membershipId() == null) {
            return;
        }
        repository.findById(event.membershipId()).ifPresent(m -> {
            lockPerson(m.getPersonId());
            m.setStatus(MembershipStatus.CANCELLED);
            m.setCancelledAt(Instant.now());
            m.setCancelReason("Payment voided: " + event.reason());
            repository.saveAndFlush(m);
            refresh(m.getPersonId());
            audit.record("MEMBERSHIP_CANCELLED", "PERSON", m.getPersonId(), m.getLocationId(),
                    Map.of("status", "ACTIVE"), Map.of("status", "CANCELLED", "reason", event.reason()));
        });
    }

    // ================================================================ helpers

    /** Re-derives the member list's snapshot (plan and paid-until) from the live memberships. */
    void refresh(UUID personId) {
        List<Membership> live = repository.findAllByPersonIdAndStatusOrderByStartDateAsc(personId, MembershipStatus.ACTIVE);
        if (live.isEmpty()) {
            persons.syncMembership(personId, null, null, null, null);
            return;
        }
        Membership last = live.get(live.size() - 1);
        persons.syncMembership(personId, last.getEndDate(), last.getPlanId(), last.getPlanName(), live.get(0).getStartDate());
    }

    private void lockPerson(UUID personId) {
        jdbc.sql("SELECT id FROM person WHERE id = :id FOR UPDATE").param("id", personId).query(UUID.class).optional();
    }

    private MembershipView view(Membership m, UUID paymentId, String receiptNo, boolean money) {
        LocalDate today = clock.today();
        Phase phase = m.getStatus() == MembershipStatus.CANCELLED ? Phase.CANCELLED
                : m.getStartDate().isAfter(today) ? Phase.UPCOMING
                : m.getEndDate().isBefore(today) ? Phase.EXPIRED : Phase.ACTIVE;
        return new MembershipView(m.getId(), m.getPlanId(), m.getPlanName(), m.getDurationMonths(), m.getStartDate(),
                m.getEndDate(), phase, ChronoUnit.DAYS.between(today, m.getEndDate()), m.getExtendedDays(), m.isLegacy(),
                m.getCreatedAt(), m.getCancelReason(),
                money ? m.getListPricePaise() : null, money ? m.getDiscountPaise() : null, money ? m.getDiscountReason() : null,
                money ? m.getJoiningFeePaise() : null, money ? m.getFinalPaise() : null,
                money ? paymentId : null, money ? receiptNo : null);
    }

    private static Map<String, Object> snapshot(Membership m, String receiptNo) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("plan", m.getPlanName());
        s.put("startDate", m.getStartDate().toString());
        s.put("endDate", m.getEndDate().toString());
        s.put("listPricePaise", m.getListPricePaise());
        s.put("discountPaise", m.getDiscountPaise());
        s.put("joiningFeePaise", m.getJoiningFeePaise());
        s.put("finalPaise", m.getFinalPaise());
        s.put("receiptNo", receiptNo);
        return s;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
