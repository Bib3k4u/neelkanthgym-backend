package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.security.Role;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

final class StaffSpecifications {

    private StaffSpecifications() {
    }

    /**
     * @param visibleTo when non-null, only staff sharing at least one of these locations are returned
     *                  (used for Location Admins; SuperAdmin passes null)
     */
    static Specification<Staff> filter(String q, Role role, UUID locationId, Boolean active, Set<UUID> visibleTo) {
        return (root, query, cb) -> {
            query.distinct(true);
            List<Predicate> predicates = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String like = "%" + escape(q.trim().toLowerCase()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("username")), like, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("fullName"), "")), like, '\\'),
                        cb.like(root.get("phone"), "%" + escape(q.trim()) + "%", '\\')));
            }
            if (role != null) {
                Join<Staff, Role> roles = root.join("roles");
                predicates.add(cb.equal(roles, role));
            }
            if (locationId != null) {
                Join<Staff, UUID> locations = root.join("locationIds");
                predicates.add(cb.equal(locations, locationId));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (visibleTo != null) {
                if (visibleTo.isEmpty()) {
                    predicates.add(cb.disjunction());
                } else {
                    Join<Staff, UUID> scope = root.join("locationIds");
                    predicates.add(scope.in(visibleTo));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
