package com.neelkanthgym.crm.payment;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.common.web.Paging;
import com.neelkanthgym.crm.payment.PaymentDtos.PaymentList;
import com.neelkanthgym.crm.payment.PaymentDtos.PaymentRow;
import com.neelkanthgym.crm.payment.PaymentDtos.ReceiptDetail;
import com.neelkanthgym.crm.payment.PaymentDtos.Status;
import com.neelkanthgym.crm.payment.PaymentDtos.Totals;
import com.neelkanthgym.crm.person.PaymentMode;
import com.neelkanthgym.crm.security.AccessPolicy;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.security.StaffPrincipal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records, voids and lists payments. Callers (sales, trials, import) supply the facts; this class guarantees the ledger rules. */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final String GYM_NAME = "Neelkanth Gym";

    /** What a caller wants recorded. */
    public record NewPayment(
            UUID personId,
            UUID locationId,
            UUID membershipId,
            PaymentType type,
            long amountPaise,
            PaymentMode mode,
            String reference,
            UUID collectedBy,
            Instant paidAt,
            String notes,
            boolean legacy,
            boolean amountKnown,
            UUID importBatchId) {
    }

    private final PaymentRepository repository;
    private final ReceiptNumbers receipts;
    private final JdbcClient jdbc;
    private final CurrentUser currentUser;
    private final AccessPolicy access;
    private final AuditService audit;
    private final BusinessClock clock;
    private final ApplicationEventPublisher events;

    // ================================================================== writes

    /** Adds a payment row. Imported history gets no receipt number (the gym's paper receipts already exist). */
    @Transactional
    public Payment record(NewPayment cmd) {
        Payment p = new Payment();
        p.setPersonId(cmd.personId());
        p.setLocationId(cmd.locationId());
        p.setMembershipId(cmd.membershipId());
        p.setType(cmd.type());
        p.setAmountPaise(cmd.amountPaise());
        p.setMode(cmd.mode());
        p.setReference(blankToNull(cmd.reference()));
        p.setCollectedBy(cmd.collectedBy());
        p.setPaidAt(cmd.paidAt());
        p.setNotes(blankToNull(cmd.notes()));
        p.setLegacy(cmd.legacy());
        p.setAmountKnown(cmd.amountKnown());
        p.setImportBatchId(cmd.importBatchId());
        if (!cmd.legacy()) {
            ReceiptNumbers.Receipt receipt = receipts.next(cmd.locationId(), clock.dateOf(cmd.paidAt()));
            p.setReceiptNo(receipt.number());
            p.setFinYear(receipt.finYear());
            p.setReceiptSeq(receipt.seq());
        }
        return repository.saveAndFlush(p);
    }

    /** Voids a payment: stamps the original and adds a negative reversal row with its own receipt number. */
    @Transactional
    public ReceiptDetail voidPayment(UUID id, String reason) {
        Payment original = repository.findById(id).orElseThrow(() -> ApiException.notFound("Payment"));
        access.requireLocation(original.getLocationId());
        if (original.getReversesPaymentId() != null) {
            throw ApiException.rule("A reversal cannot be voided");
        }
        if (original.getVoidedAt() != null) {
            throw ApiException.rule("This payment has already been voided");
        }
        UUID me = currentUser.idOrNull();
        Instant now = Instant.now();
        original.setVoidedAt(now);
        original.setVoidedBy(me);
        original.setVoidReason(reason.trim());
        repository.saveAndFlush(original);

        Payment reversal = new Payment();
        reversal.setPersonId(original.getPersonId());
        reversal.setLocationId(original.getLocationId());
        reversal.setMembershipId(original.getMembershipId());
        reversal.setType(original.getType());
        reversal.setAmountPaise(-original.getAmountPaise());
        reversal.setMode(original.getMode());
        reversal.setCollectedBy(me);
        reversal.setPaidAt(now);
        reversal.setNotes("Void: " + reason.trim());
        reversal.setReversesPaymentId(original.getId());
        reversal.setAmountKnown(original.isAmountKnown());
        reversal.setLegacy(original.isLegacy());
        if (!original.isLegacy()) {
            ReceiptNumbers.Receipt receipt = receipts.next(original.getLocationId(), clock.dateOf(now));
            reversal.setReceiptNo(receipt.number());
            reversal.setFinYear(receipt.finYear());
            reversal.setReceiptSeq(receipt.seq());
        }
        repository.saveAndFlush(reversal);

        audit.record("PAYMENT_VOIDED", "PAYMENT", original.getId(), original.getLocationId(),
                Map.of("amountPaise", original.getAmountPaise(), "receiptNo", String.valueOf(original.getReceiptNo())),
                Map.of("reason", reason.trim(), "reversalId", reversal.getId().toString()));
        events.publishEvent(new PaymentVoidedEvent(original.getId(), original.getPersonId(), original.getMembershipId(),
                original.getLocationId(), original.getType(), reason.trim()));
        return receipt(id);
    }

    // =================================================================== reads

    public record Filter(UUID locationId, UUID personId, LocalDate from, LocalDate to, PaymentMode mode,
            UUID collectedBy, PaymentType type, String q, Boolean legacy) {
    }

    @Transactional(readOnly = true)
    public PaymentList list(Filter f, Integer page, Integer size) {
        Where where = scope(f);
        int pageIndex = page == null || page < 0 ? 0 : page;
        int pageSize = Paging.of(page, size, org.springframework.data.domain.Sort.unsorted()).getPageSize();

        long total = where.apply(jdbc.sql("SELECT count(*) " + FROM + where.sql())).query(Long.class).single();
        List<PaymentRow> rows = where.apply(jdbc.sql(SELECT + FROM + where.sql()
                        + " ORDER BY pay.paid_at DESC, pay.id DESC LIMIT :limit OFFSET :offset"))
                .param("limit", pageSize).param("offset", (long) pageIndex * pageSize)
                .query(ROW).list();

        Map<PaymentMode, Long> byMode = new EnumMap<>(PaymentMode.class);
        long net = 0;
        for (var entry : where.apply(jdbc.sql("SELECT pay.mode AS mode, COALESCE(SUM(pay.amount_paise), 0) AS total " + FROM
                + where.sql() + (where.sql().isEmpty() ? " WHERE " : " AND ") + "pay.amount_known GROUP BY pay.mode"))
                .query((rs, n) -> Map.entry(PaymentMode.valueOf(rs.getString("mode")), rs.getLong("total"))).list()) {
            byMode.put(entry.getKey(), entry.getValue());
            net += entry.getValue();
        }
        int pages = (int) Math.ceil(total / (double) pageSize);
        return new PaymentList(rows, pageIndex, pageSize, total, pages, new Totals(net, total, byMode));
    }

    @Transactional(readOnly = true)
    public ReceiptDetail receipt(UUID id) {
        PaymentRow row = jdbc.sql(SELECT + FROM + " WHERE pay.id = :id").param("id", id).query(ROW).optional()
                .orElseThrow(() -> ApiException.notFound("Payment"));
        access.requireLocation(row.locationId());
        return jdbc.sql("""
                SELECT lo.name AS lname, lo.address_line, lo.city, lo.pincode, lo.phone AS lphone,
                       pay.membership_id, pay.notes, pay.voided_at, pay.void_reason,
                       m.plan_name, m.start_date, m.end_date, m.list_price_paise, m.discount_paise, m.discount_reason,
                       m.joining_fee_paise,
                       COALESCE(NULLIF(vs.full_name, ''), vs.username) AS voided_by_name,
                       orig.receipt_no AS reversed_receipt, rev.receipt_no AS reversal_receipt
                FROM payment pay
                JOIN location lo ON lo.id = pay.location_id
                LEFT JOIN membership m ON m.id = pay.membership_id
                LEFT JOIN staff vs ON vs.id = pay.voided_by
                LEFT JOIN payment orig ON orig.id = pay.reverses_payment_id
                LEFT JOIN payment rev ON rev.reverses_payment_id = pay.id
                WHERE pay.id = :id
                """)
                .param("id", id)
                .query((rs, n) -> new ReceiptDetail(row, GYM_NAME, rs.getString("lname"),
                        joinAddress(rs.getString("address_line"), rs.getString("city"), rs.getString("pincode")),
                        rs.getString("lphone"), rs.getObject("membership_id", UUID.class), rs.getString("plan_name"),
                        rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class),
                        nullableLong(rs, "list_price_paise"), nullableLong(rs, "discount_paise"), rs.getString("discount_reason"),
                        nullableLong(rs, "joining_fee_paise"), rs.getString("notes"),
                        rs.getObject("voided_at", java.time.OffsetDateTime.class) == null ? null
                                : rs.getObject("voided_at", java.time.OffsetDateTime.class).toInstant(),
                        rs.getString("voided_by_name"), rs.getString("void_reason"), rs.getString("reversed_receipt"),
                        rs.getString("reversal_receipt")))
                .single();
    }

    // ================================================================ helpers

    private Where scope(Filter f) {
        StaffPrincipal me = currentUser.require();
        Where w = new Where();
        if (f.locationId() != null) {
            access.requireLocation(f.locationId());
            w.add("pay.location_id = :location", "location", f.locationId());
        } else if (!me.isSuperAdmin()) {
            if (me.locationIds().isEmpty()) {
                w.add("1 = 0", null, null);
            } else {
                w.add("pay.location_id IN (:visible)", "visible", me.locationIds());
            }
        }
        if (f.personId() != null) {
            w.add("pay.person_id = :person", "person", f.personId());
        }
        if (f.from() != null) {
            w.add("pay.paid_at >= :from", "from", java.sql.Timestamp.from(clock.startOfDay(f.from())));
        }
        if (f.to() != null) {
            w.add("pay.paid_at < :to", "to", java.sql.Timestamp.from(clock.startOfDay(f.to().plusDays(1))));
        }
        if (f.mode() != null) {
            w.add("pay.mode = :mode", "mode", f.mode().name());
        }
        if (f.collectedBy() != null) {
            w.add("pay.collected_by = :collector", "collector", f.collectedBy());
        }
        if (f.type() != null) {
            w.add("pay.type = :type", "type", f.type().name());
        }
        if (f.legacy() != null) {
            w.add("pay.legacy = :legacy", "legacy", f.legacy());
        }
        if (f.q() != null && !f.q().isBlank()) {
            String text = f.q().trim();
            String digits = text.replaceAll("\\D", "");
            String like = "%" + text.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            w.addWithParams("(lower(pe.full_name) LIKE :like OR lower(pay.receipt_no) LIKE :like"
                    + (digits.length() >= 3 ? " OR pe.phone LIKE :digits" : "") + ")",
                    digits.length() >= 3 ? Map.of("like", like, "digits", "%" + digits + "%") : Map.of("like", like));
        }
        return w;
    }

    private static final String SELECT = """
            SELECT pay.id, pay.receipt_no, pay.paid_at, pay.person_id, pe.full_name AS person_name, pe.phone AS person_phone,
                   pay.location_id, lo.code AS location_code, pay.type, pay.amount_paise, pay.mode, pay.reference,
                   pay.collected_by, COALESCE(NULLIF(st.full_name, ''), st.username) AS collector,
                   pay.reverses_payment_id, pay.voided_at, m.plan_name, pay.legacy, pay.amount_known, pay.void_reason, pay.notes
            """;
    private static final String FROM = """
            FROM payment pay
            JOIN person pe ON pe.id = pay.person_id
            JOIN location lo ON lo.id = pay.location_id
            LEFT JOIN staff st ON st.id = pay.collected_by
            LEFT JOIN membership m ON m.id = pay.membership_id
            """;

    private static final RowMapper<PaymentRow> ROW = (rs, n) -> {
        boolean reversal = rs.getObject("reverses_payment_id") != null;
        boolean voided = rs.getObject("voided_at") != null;
        Status status = reversal ? Status.REVERSAL : voided ? Status.VOIDED : Status.PAID;
        return new PaymentRow(rs.getObject("id", UUID.class), rs.getString("receipt_no"),
                rs.getObject("paid_at", java.time.OffsetDateTime.class).toInstant(),
                rs.getObject("person_id", UUID.class), rs.getString("person_name"), rs.getString("person_phone"),
                rs.getObject("location_id", UUID.class), rs.getString("location_code"),
                PaymentType.valueOf(rs.getString("type")), rs.getLong("amount_paise"),
                PaymentMode.valueOf(rs.getString("mode")), rs.getString("reference"),
                rs.getObject("collected_by", UUID.class), rs.getString("collector"), status, rs.getString("plan_name"),
                rs.getBoolean("legacy"), rs.getBoolean("amount_known"),
                reversal ? rs.getString("notes") : rs.getString("void_reason"));
    };

    private static String joinAddress(String... parts) {
        List<String> present = new ArrayList<>();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                present.add(part.trim());
            }
        }
        return String.join(", ", present);
    }

    private static Long nullableLong(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Tiny builder for the optional filters (every value is bound as a parameter, never concatenated). */
    private static final class Where {
        private final List<String> clauses = new ArrayList<>();
        private final Map<String, Object> params = new HashMap<>();

        void add(String clause, String name, Object value) {
            clauses.add(clause);
            if (name != null) {
                params.put(name, value);
            }
        }

        void addWithParams(String clause, Map<String, Object> values) {
            clauses.add(clause);
            params.putAll(values);
        }

        String sql() {
            return clauses.isEmpty() ? "" : " WHERE " + String.join(" AND ", clauses);
        }

        JdbcClient.StatementSpec apply(JdbcClient.StatementSpec spec) {
            return spec.params(params);
        }
    }
}
