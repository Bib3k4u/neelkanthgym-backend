package com.neelkanthgym.crm.importer;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.error.ErrorCode;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.common.util.PhoneNumbers;
import com.neelkanthgym.crm.common.util.UuidV7;
import com.neelkanthgym.crm.importer.ImportDtos.BatchView;
import com.neelkanthgym.crm.importer.ImportDtos.CommitResult;
import com.neelkanthgym.crm.importer.ImportDtos.DryRunResult;
import com.neelkanthgym.crm.importer.ImportDtos.ImportRequest;
import com.neelkanthgym.crm.importer.ImportDtos.RowInput;
import com.neelkanthgym.crm.importer.ImportDtos.RowResult;
import com.neelkanthgym.crm.importer.ImportDtos.RowStatus;
import com.neelkanthgym.crm.location.LocationService;
import com.neelkanthgym.crm.membership.MembershipDates;
import com.neelkanthgym.crm.membership.MembershipService;
import com.neelkanthgym.crm.person.PaymentMode;
import com.neelkanthgym.crm.person.Person;
import com.neelkanthgym.crm.person.PersonService;
import com.neelkanthgym.crm.plan.PricingService;
import com.neelkanthgym.crm.plan.PricingService.PlanInfo;
import com.neelkanthgym.crm.security.AccessPolicy;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.staff.StaffDirectory;
import com.neelkanthgym.crm.staff.StaffDirectory.StaffRef;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fast entry of existing members: name, phone, plan, start date, who collected and how. The expiry date and
 * the amount are worked out. A dry run reports every problem row by row; the commit creates people, memberships
 * and (legacy) payments under one batch id so a bad import can be rolled back as a whole.
 */
@Service
@RequiredArgsConstructor
public class ImportService {

    private static final int MAX_YEARS_BACK = 5;
    private static final int MAX_DAYS_AHEAD = 31;
    private static final long MAX_AMOUNT_PAISE = 10_000_000;
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            strict("d/M/uuuu"), strict("d-M-uuuu"), strict("d.M.uuuu"), strict("d/M/uu"),
            strict("d MMM uuuu"), strict("d-MMM-uuuu"));

    /** Strict, so 31/02/2026 is an error rather than quietly becoming 28 February. */
    private static DateTimeFormatter strict(String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH).withResolverStyle(java.time.format.ResolverStyle.STRICT);
    }

    private final PersonService persons;
    private final MembershipService memberships;
    private final PricingService pricing;
    private final StaffDirectory staff;
    private final LocationService locations;
    private final AccessPolicy access;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final BusinessClock clock;
    private final JdbcClient jdbc;

    // ================================================================ dry run

    @Transactional(readOnly = true)
    public DryRunResult dryRun(ImportRequest req) {
        access.requireLocation(req.locationId());
        List<RowResult> rows = validate(req.locationId(), req.rows());
        int ok = (int) rows.stream().filter(r -> r.status() == RowStatus.OK).count();
        return new DryRunResult(rows, ok, rows.size() - ok);
    }

    // ================================================================= commit

    @Transactional
    public CommitResult commit(ImportRequest req) {
        access.requireLocation(req.locationId());
        locations.requireActiveLocations(Set.of(req.locationId()));
        List<RowResult> rows = validate(req.locationId(), req.rows());
        List<RowResult> good = rows.stream().filter(r -> r.status() == RowStatus.OK).toList();
        int bad = rows.size() - good.size();
        if (bad > 0 && !Boolean.TRUE.equals(req.skipInvalid())) {
            throw ApiException.rule(bad + (bad == 1 ? " row has a problem" : " rows have problems")
                    + ". Fix them, or choose to import only the good rows");
        }
        if (good.isEmpty()) {
            throw ApiException.rule("There is nothing to import");
        }
        UUID batchId = UuidV7.next();
        jdbc.sql("""
                INSERT INTO import_batch (id, location_id, rows_total, rows_imported, rows_skipped, status, created_at, created_by)
                VALUES (:id, :location, :total, :imported, :skipped, 'COMMITTED', now(), :by)
                """)
                .param("id", batchId).param("location", req.locationId()).param("total", rows.size())
                .param("imported", good.size()).param("skipped", bad).param("by", currentUser.idOrNull()).update();

        Map<UUID, PlanInfo> plansById = new HashMap<>();
        pricing.activePlans().forEach(p -> plansById.put(p.id(), p));
        for (RowResult r : good) {
            Person p = persons.createForImport(r.fullName(), r.phone(), req.locationId(), batchId);
            PlanInfo plan = plansById.get(r.planId());
            memberships.createImported(new MembershipService.ImportedMembership(p.getId(), req.locationId(), plan.id(),
                    plan.name(), plan.durationMonths(), r.startDate(), r.amountPaise(), r.amountGiven(), r.mode(),
                    r.collectedById(), batchId));
        }
        audit.record("IMPORT_COMMITTED", "IMPORT", batchId, req.locationId(), null,
                Map.of("imported", good.size(), "skipped", bad, "rows", rows.size()));
        return new CommitResult(batchId, good.size(), bad, rows);
    }

    // ================================================================ rollback

    @Transactional
    public BatchView rollback(UUID batchId) {
        var batch = jdbc.sql("SELECT location_id, status FROM import_batch WHERE id = :id FOR UPDATE").param("id", batchId)
                .query((rs, n) -> new Object[] {rs.getObject("location_id", UUID.class), rs.getString("status")}).optional()
                .orElseThrow(() -> ApiException.notFound("Import"));
        UUID locationId = (UUID) batch[0];
        access.requireLocation(locationId);
        if (!"COMMITTED".equals(batch[1])) {
            throw ApiException.rule("This import was already rolled back");
        }
        long touched = jdbc.sql("""
                SELECT count(*) FROM person p WHERE p.import_batch_id = :batch AND (
                    EXISTS (SELECT 1 FROM membership m WHERE m.person_id = p.id AND m.import_batch_id IS DISTINCT FROM :batch)
                 OR EXISTS (SELECT 1 FROM payment y WHERE y.person_id = p.id AND y.import_batch_id IS DISTINCT FROM :batch)
                 OR EXISTS (SELECT 1 FROM person_trial t WHERE t.person_id = p.id)
                 OR EXISTS (SELECT 1 FROM person_note n WHERE n.person_id = p.id)
                 OR EXISTS (SELECT 1 FROM person_transfer x WHERE x.person_id = p.id)
                 OR EXISTS (SELECT 1 FROM audit_log a WHERE a.entity_type = 'PERSON' AND a.entity_id = p.id
                            AND a.action IN ('PERSON_UPDATED', 'PERSON_FOLLOW_UP', 'PERSON_STAGE_CHANGED', 'PERSON_TRANSFERRED',
                                             'PERSON_NOTE_ADDED', 'PERSON_TRIAL_RECORDED', 'PAYMENT_VOIDED', 'MEMBERSHIP_EXTENDED')))
                """)
                .param("batch", batchId).query(Long.class).single();
        if (touched > 0) {
            throw ApiException.rule(touched + (touched == 1 ? " person from this import has" : " people from this import have")
                    + " been changed since (edited, sold to or extended), so it can no longer be rolled back");
        }
        jdbc.sql("DELETE FROM payment WHERE import_batch_id = :b").param("b", batchId).update();
        jdbc.sql("DELETE FROM membership_extension WHERE membership_id IN (SELECT id FROM membership WHERE import_batch_id = :b)")
                .param("b", batchId).update();
        jdbc.sql("DELETE FROM membership WHERE import_batch_id = :b").param("b", batchId).update();
        int removed = jdbc.sql("DELETE FROM person WHERE import_batch_id = :b").param("b", batchId).update();
        jdbc.sql("UPDATE import_batch SET status = 'ROLLED_BACK', rolled_back_at = now(), rolled_back_by = :by WHERE id = :id")
                .param("by", currentUser.idOrNull()).param("id", batchId).update();
        audit.record("IMPORT_ROLLED_BACK", "IMPORT", batchId, locationId, null, Map.of("peopleRemoved", removed));
        return batches(null, batchId).get(0);
    }

    @Transactional(readOnly = true)
    public List<BatchView> history(UUID locationId) {
        if (locationId != null) {
            access.requireLocation(locationId);
        }
        return batches(locationId, null);
    }

    private List<BatchView> batches(UUID locationId, UUID batchId) {
        var principal = currentUser.require();
        StringBuilder sql = new StringBuilder("""
                SELECT b.id, b.location_id, l.code, b.rows_total, b.rows_imported, b.rows_skipped, b.status, b.created_at,
                       COALESCE(NULLIF(s.full_name, ''), s.username) AS by_name, b.rolled_back_at
                FROM import_batch b JOIN location l ON l.id = b.location_id LEFT JOIN staff s ON s.id = b.created_by
                WHERE 1 = 1
                """);
        Map<String, Object> params = new HashMap<>();
        if (locationId != null) {
            sql.append(" AND b.location_id = :location");
            params.put("location", locationId);
        } else if (!principal.isSuperAdmin()) {
            sql.append(" AND b.location_id IN (:visible)");
            params.put("visible", principal.locationIds().isEmpty() ? Set.of(UUID.randomUUID()) : principal.locationIds());
        }
        if (batchId != null) {
            sql.append(" AND b.id = :batch");
            params.put("batch", batchId);
        }
        sql.append(" ORDER BY b.created_at DESC LIMIT 50");
        return jdbc.sql(sql.toString()).params(params).query((rs, n) -> new BatchView(rs.getObject("id", UUID.class),
                rs.getObject("location_id", UUID.class), rs.getString("code"), rs.getInt("rows_total"), rs.getInt("rows_imported"),
                rs.getInt("rows_skipped"), rs.getString("status"),
                rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant(), rs.getString("by_name"),
                rs.getObject("rolled_back_at", java.time.OffsetDateTime.class) == null ? null
                        : rs.getObject("rolled_back_at", java.time.OffsetDateTime.class).toInstant())).list();
    }

    // =============================================================== validation

    private List<RowResult> validate(UUID locationId, List<RowInput> inputs) {
        LocalDate today = clock.today();
        List<PlanInfo> plans = pricing.activePlans();
        Map<String, String> taken = persons.peopleByPhone(inputs.stream().map(i -> safePhone(i.phone())).filter(p -> p != null).toList());
        Map<String, Integer> seenPhones = new HashMap<>();
        Map<String, List<StaffRef>> staffCache = new HashMap<>();
        List<RowResult> results = new ArrayList<>();

        for (int i = 0; i < inputs.size(); i++) {
            RowInput in = inputs.get(i);
            int rowNo = i + 1;
            List<String> errors = new ArrayList<>();

            String name = in.name() == null ? "" : in.name().trim().replaceAll("\\s+", " ");
            if (name.isEmpty()) {
                errors.add("Enter a name");
            } else if (name.length() > 50) {
                errors.add("Name is at most 50 characters");
            }

            String phone = null;
            if (in.phone() == null || in.phone().isBlank()) {
                errors.add("Enter a phone number");
            } else {
                phone = safePhone(in.phone());
                if (phone == null) {
                    errors.add("Phone number is not valid");
                } else if (taken.containsKey(phone)) {
                    errors.add("Already in the system as " + taken.get(phone));
                } else if (seenPhones.containsKey(phone)) {
                    errors.add("Same phone number as row " + seenPhones.get(phone));
                } else {
                    seenPhones.put(phone, rowNo);
                }
            }

            PlanInfo plan = null;
            PlanMatcher.Match match = PlanMatcher.match(in.plan(), plans);
            switch (match) {
                case PlanMatcher.Found f -> plan = f.plan();
                case PlanMatcher.NotFound nf -> errors.add(nf.hint());
                case PlanMatcher.Ambiguous a -> errors.add("More than one plan fits (" + String.join(", ",
                        a.plans().stream().map(PlanInfo::name).toList()) + "). Type the exact plan name");
            }

            LocalDate start = parseDate(in.startDate(), errors, today);

            PaymentMode mode = parseMode(in.paymentMode(), errors);

            StaffRef collector = null;
            if (in.collectedBy() == null || in.collectedBy().isBlank()) {
                errors.add("Enter who collected the payment");
            } else {
                List<StaffRef> found = staffCache.computeIfAbsent(in.collectedBy().trim().toLowerCase(Locale.ROOT),
                        k -> staff.findByName(in.collectedBy()));
                if (found.isEmpty()) {
                    errors.add("No staff member named \"" + in.collectedBy().trim() + "\". Add them under Staff first");
                } else if (found.size() > 1) {
                    errors.add("More than one staff member is called \"" + in.collectedBy().trim() + "\". Use their username");
                } else {
                    collector = found.get(0);
                }
            }

            Long amount = null;
            boolean amountGiven = false;
            if (in.amount() != null && !in.amount().isBlank()) {
                Long typed = parseRupees(in.amount());
                if (typed == null || typed <= 0 || typed > MAX_AMOUNT_PAISE) {
                    errors.add("Amount must be a number of rupees between 1 and 1,00,000");
                } else {
                    amount = typed;
                    amountGiven = true;
                }
            }
            if (amount == null && plan != null && start != null) {
                OptionalLong price = pricing.historicPrice(plan.id(), locationId, start);
                if (price.isPresent()) {
                    amount = price.getAsLong();
                } else {
                    errors.add("No price is set for " + plan.name() + " at this location. Enter the amount");
                }
            }

            LocalDate end = plan != null && start != null ? MembershipDates.endDate(start, plan.durationMonths()) : null;
            results.add(new RowResult(rowNo, errors.isEmpty() ? RowStatus.OK : RowStatus.ERROR, errors, name, phone,
                    plan == null ? null : plan.id(), plan == null ? null : plan.name(), start, end, amount, amountGiven, mode,
                    collector == null ? null : collector.id(), collector == null ? null : collector.name()));
        }
        return results;
    }

    private static String safePhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return PhoneNumbers.normalize(raw);
        } catch (ApiException e) {
            return null;
        }
    }

    private LocalDate parseDate(String raw, List<String> errors, LocalDate today) {
        if (raw == null || raw.isBlank()) {
            errors.add("Enter the plan start date");
            return null;
        }
        String text = raw.trim();
        LocalDate parsed = null;
        for (DateTimeFormatter f : DATE_FORMATS) {
            try {
                parsed = LocalDate.parse(text, f);
                break;
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        if (parsed == null) {
            errors.add("Start date \"" + text + "\" is not a date. Use dd/mm/yyyy");
            return null;
        }
        if (parsed.isBefore(today.minusYears(MAX_YEARS_BACK)) || parsed.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            errors.add("Start date looks wrong (" + parsed + ")");
            return null;
        }
        return parsed;
    }

    private static PaymentMode parseMode(String raw, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("Enter how the payment was made");
            return null;
        }
        String t = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        return switch (t) {
            case "cash" -> PaymentMode.CASH;
            case "upi", "gpay", "googlepay", "phonepe", "paytm", "bhim", "online" -> PaymentMode.UPI;
            case "card", "creditcard", "debitcard", "pos" -> PaymentMode.CARD;
            case "bank", "banktransfer", "neft", "imps", "rtgs", "cheque", "check" -> PaymentMode.BANK_TRANSFER;
            case "other" -> PaymentMode.OTHER;
            default -> {
                errors.add("Payment mode \"" + raw.trim() + "\" is not Cash, UPI, Card, Bank transfer or Other");
                yield null;
            }
        };
    }

    /** "1500", "1,500", "₹1,500.50" → paise; null when it is not a plain amount. */
    static Long parseRupees(String raw) {
        String cleaned = raw.toLowerCase(Locale.ROOT).replaceAll("[,\\s₹]|rs\\.?", "");
        if (!cleaned.matches("\\d+(\\.\\d{1,2})?")) {
            return null;
        }
        return Math.round(Double.parseDouble(cleaned) * 100);
    }
}
