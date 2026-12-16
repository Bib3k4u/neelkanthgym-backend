package com.neelkanthgym.crm.person;

import com.neelkanthgym.crm.common.util.UuidV7;
import com.neelkanthgym.crm.person.PersonDtos.NoteView;
import com.neelkanthgym.crm.person.PersonDtos.TransferView;
import com.neelkanthgym.crm.person.PersonDtos.TrialView;
import com.neelkanthgym.crm.staff.StaffDirectory;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** The append-only history around a person: trial visits, transfers and notes. */
@Component
@RequiredArgsConstructor
class PersonActivityStore {

    private final JdbcClient jdbc;
    private final StaffDirectory staff;

    UUID addTrial(UUID personId, UUID locationId, LocalDate visitDate, TrialType type, long feePaise,
            PaymentMode mode, String notes, UUID by) {
        UUID id = UuidV7.next();
        jdbc.sql("""
                INSERT INTO person_trial (id, person_id, location_id, visit_date, trial_type, fee_paise,
                                          payment_mode, notes, created_at, created_by)
                VALUES (:id, :person, :location, :date, :type, :fee, :mode, :notes, now(), :by)
                """)
                .param("id", id).param("person", personId).param("location", locationId)
                .param("date", visitDate).param("type", type.name()).param("fee", feePaise)
                .param("mode", mode == null ? null : mode.name()).param("notes", notes).param("by", by)
                .update();
        return id;
    }

    void addTransfer(UUID personId, UUID from, UUID to, String reason, UUID by) {
        jdbc.sql("""
                INSERT INTO person_transfer (id, person_id, from_location_id, to_location_id, reason, transferred_at, transferred_by)
                VALUES (:id, :person, :from, :to, :reason, now(), :by)
                """)
                .param("id", UuidV7.next()).param("person", personId).param("from", from).param("to", to)
                .param("reason", reason).param("by", by)
                .update();
    }

    void addNote(UUID personId, String body, UUID by) {
        jdbc.sql("INSERT INTO person_note (id, person_id, body, created_at, created_by) VALUES (:id, :person, :body, now(), :by)")
                .param("id", UuidV7.next()).param("person", personId).param("body", body).param("by", by)
                .update();
    }

    List<TrialView> trials(UUID personId) {
        List<TrialRow> raw = jdbc.sql("""
                SELECT id, visit_date, trial_type, fee_paise, payment_mode, notes, location_id, created_at, created_by
                FROM person_trial WHERE person_id = :person ORDER BY visit_date DESC, created_at DESC
                """).param("person", personId).query(PersonActivityStore::trialRow).list();
        Map<UUID, String> names = names(raw.stream().map(TrialRow::by).collect(Collectors.toSet()));
        return raw.stream().map(r -> new TrialView(r.id(), r.date(), r.type(), r.fee(), r.mode(), r.notes(),
                r.location(), names.get(r.by()), r.createdAt())).toList();
    }

    List<TransferView> transfers(UUID personId) {
        record Row(UUID id, UUID from, String fromName, UUID to, String toName, String reason, Instant at, UUID by) {
        }
        List<Row> raw = jdbc.sql("""
                SELECT t.id, t.from_location_id, f.name AS from_name, t.to_location_id, d.name AS to_name,
                       t.reason, t.transferred_at, t.transferred_by
                FROM person_transfer t
                JOIN location f ON f.id = t.from_location_id
                JOIN location d ON d.id = t.to_location_id
                WHERE t.person_id = :person ORDER BY t.transferred_at DESC
                """).param("person", personId)
                .query((rs, n) -> new Row(rs.getObject("id", UUID.class), rs.getObject("from_location_id", UUID.class),
                        rs.getString("from_name"), rs.getObject("to_location_id", UUID.class), rs.getString("to_name"),
                        rs.getString("reason"), rs.getTimestamp("transferred_at").toInstant(),
                        rs.getObject("transferred_by", UUID.class)))
                .list();
        Map<UUID, String> names = names(raw.stream().map(Row::by).collect(Collectors.toSet()));
        return raw.stream().map(r -> new TransferView(r.id(), r.from(), r.fromName(), r.to(), r.toName(), r.reason(),
                r.at(), names.get(r.by()))).toList();
    }

    List<NoteView> notes(UUID personId) {
        record Row(UUID id, String body, Instant at, UUID by) {
        }
        List<Row> raw = jdbc.sql("SELECT id, body, created_at, created_by FROM person_note WHERE person_id = :person ORDER BY created_at DESC")
                .param("person", personId)
                .query((rs, n) -> new Row(rs.getObject("id", UUID.class), rs.getString("body"),
                        rs.getTimestamp("created_at").toInstant(), rs.getObject("created_by", UUID.class)))
                .list();
        Map<UUID, String> names = names(raw.stream().map(Row::by).collect(Collectors.toSet()));
        return raw.stream().map(r -> new NoteView(r.id(), r.body(), r.at(), names.get(r.by()))).toList();
    }

    private Map<UUID, String> names(Set<UUID> ids) {
        ids.remove(null);
        return staff.displayNames(ids);
    }

    private record TrialRow(UUID id, LocalDate date, TrialType type, long fee, PaymentMode mode, String notes,
            UUID location, Instant createdAt, UUID by) {
    }

    private static TrialRow trialRow(ResultSet rs, int n) throws SQLException {
        String mode = rs.getString("payment_mode");
        return new TrialRow(rs.getObject("id", UUID.class), rs.getObject("visit_date", LocalDate.class),
                TrialType.valueOf(rs.getString("trial_type")), rs.getLong("fee_paise"),
                mode == null ? null : PaymentMode.valueOf(mode), rs.getString("notes"),
                rs.getObject("location_id", UUID.class), rs.getTimestamp("created_at").toInstant(),
                rs.getObject("created_by", UUID.class));
    }
}
