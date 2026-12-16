package com.neelkanthgym.crm.staff;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only questions other modules ask about staff, so they never touch staff tables themselves. */
@Service
@RequiredArgsConstructor
public class StaffDirectory {

    public record StaffRef(UUID id, String name) {
    }

    private final JdbcClient jdbc;

    /** Display names, including people who have since been removed (history keeps showing who did what). */
    @Transactional(readOnly = true)
    public Map<UUID, String> displayNames(Collection<UUID> ids) {
        Map<UUID, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        jdbc.sql("SELECT id, COALESCE(NULLIF(full_name, ''), username) AS name FROM staff WHERE id IN (:ids)")
                .param("ids", ids)
                .query((rs, n) -> names.put(rs.getObject("id", UUID.class), rs.getString("name")))
                .list();
        return names;
    }

    /** Active trainers who work at the location, for the "assigned trainer" choice. */
    @Transactional(readOnly = true)
    public List<StaffRef> trainersAt(UUID locationId) {
        return jdbc.sql("""
                SELECT s.id, COALESCE(NULLIF(s.full_name, ''), s.username) AS name
                FROM staff s
                JOIN staff_role r ON r.staff_id = s.id AND r.role = 'TRAINER'
                JOIN staff_location l ON l.staff_id = s.id AND l.location_id = :location
                WHERE s.deleted_at IS NULL AND s.active
                ORDER BY name
                """)
                .param("location", locationId)
                .query((rs, n) -> new StaffRef(rs.getObject("id", UUID.class), rs.getString("name")))
                .list();
    }

    @Transactional(readOnly = true)
    public boolean isActiveTrainerAt(UUID staffId, UUID locationId) {
        return trainersAt(locationId).stream().anyMatch(t -> t.id().equals(staffId));
    }

    /** Live staff whose full name or username matches the text (case and spacing ignored). More than one means "ambiguous". */
    @Transactional(readOnly = true)
    public List<StaffRef> findByName(String text) {
        String needle = text.trim().replaceAll("\\s+", " ").toLowerCase();
        return jdbc.sql("""
                SELECT id, COALESCE(NULLIF(full_name, ''), username) AS name FROM staff
                WHERE deleted_at IS NULL AND active
                  AND (lower(regexp_replace(trim(full_name), '\\s+', ' ', 'g')) = :needle OR lower(username) = :needle)
                """)
                .param("needle", needle)
                .query((rs, n) -> new StaffRef(rs.getObject("id", UUID.class), rs.getString("name")))
                .list();
    }
}
