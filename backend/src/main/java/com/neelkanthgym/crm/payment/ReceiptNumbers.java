package com.neelkanthgym.crm.payment;

import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gap-free receipt numbers per location and financial year (April to March), e.g. {@code LNX/2026-27/000123}.
 * The counter row is locked by the upsert until the surrounding transaction ends, so two counters at the same
 * branch queue up instead of colliding, and a rolled-back sale gives its number back.
 */
@Component
@RequiredArgsConstructor
class ReceiptNumbers {

    record Receipt(String number, String finYear, int seq) {
    }

    private final JdbcClient jdbc;

    @Transactional(propagation = Propagation.MANDATORY)
    Receipt next(UUID locationId, LocalDate date) {
        String fy = financialYear(date);
        int seq = jdbc.sql("""
                INSERT INTO receipt_counter (location_id, fin_year, last_seq) VALUES (:location, :fy, 1)
                ON CONFLICT (location_id, fin_year) DO UPDATE SET last_seq = receipt_counter.last_seq + 1
                RETURNING last_seq
                """)
                .param("location", locationId).param("fy", fy)
                .query(Integer.class).single();
        String code = jdbc.sql("SELECT code FROM location WHERE id = :id").param("id", locationId).query(String.class).single();
        return new Receipt("%s/%s/%06d".formatted(code, fy, seq), fy, seq);
    }

    static String financialYear(LocalDate date) {
        int start = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        return "%d-%02d".formatted(start, (start + 1) % 100);
    }
}
