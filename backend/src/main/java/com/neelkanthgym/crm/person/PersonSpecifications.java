package com.neelkanthgym.crm.person;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

final class PersonSpecifications {

    private PersonSpecifications() {
    }

    /**
     * @param visibleLocations null for "every location" (SuperAdmin), otherwise the caller's locations
     * @param onlyAssignedTo   when set, the caller may only see people assigned to this staff member (trainers)
     */
    static Specification<Person> filter(String q, UUID locationId, PersonStage stage, UUID trainerId,
            LeadSource source, LocalDate followUpDueBy, Set<UUID> visibleLocations, UUID onlyAssignedTo,
            MembershipStanding standing, LocalDate expiryFrom, LocalDate expiryTo, UUID planId, LocalDate today) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String text = q.trim();
                String digits = text.replaceAll("\\D", "");
                Predicate byName = cb.like(cb.lower(root.get("fullName")), "%" + escape(text.toLowerCase()) + "%", '\\');
                // Typing digits finds phone numbers; "98111" matches +919811122233.
                all.add(digits.length() >= 3
                        ? cb.or(byName, cb.like(root.get("phone"), "%" + digits + "%"))
                        : byName);
            }
            if (locationId != null) {
                all.add(cb.equal(root.get("locationId"), locationId));
            }
            if (stage != null) {
                all.add(cb.equal(root.get("stage"), stage));
            }
            if (trainerId != null) {
                all.add(cb.equal(root.get("assignedTrainerId"), trainerId));
            }
            if (source != null) {
                all.add(cb.equal(root.get("source"), source));
            }
            if (followUpDueBy != null) {
                all.add(cb.lessThanOrEqualTo(root.<LocalDate>get("followUpDate"), followUpDueBy));
                all.add(root.get("stage").in(PersonStage.LEAD, PersonStage.TRIAL));
                all.add(cb.or(cb.isNull(root.get("followUpStatus")),
                        cb.not(root.get("followUpStatus").in(FollowUpStatus.JOINED, FollowUpStatus.NOT_INTERESTED))));
            }
            if (standing != null) {
                switch (standing) {
                    case ACTIVE -> all.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("paidUntil"), today));
                    case EXPIRED -> all.add(cb.lessThan(root.<LocalDate>get("paidUntil"), today));
                    case NONE -> all.add(cb.isNull(root.get("paidUntil")));
                }
            }
            if (expiryFrom != null) {
                all.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("paidUntil"), expiryFrom));
            }
            if (expiryTo != null) {
                all.add(cb.lessThanOrEqualTo(root.<LocalDate>get("paidUntil"), expiryTo));
            }
            if (planId != null) {
                all.add(cb.equal(root.get("currentPlanId"), planId));
            }
            if (visibleLocations != null) {
                all.add(visibleLocations.isEmpty() ? cb.disjunction() : root.get("locationId").in(visibleLocations));
            }
            if (onlyAssignedTo != null) {
                all.add(cb.equal(root.get("assignedTrainerId"), onlyAssignedTo));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
