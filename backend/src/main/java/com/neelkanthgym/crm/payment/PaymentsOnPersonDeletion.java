package com.neelkanthgym.crm.payment;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.person.PersonDeletionEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Receipted payments are the books and keep a person from being deleted; imported (receipt-less) payments go with them. */
@Component
@RequiredArgsConstructor
class PaymentsOnPersonDeletion {

    private final JdbcClient jdbc;

    @EventListener
    @Order(PersonDeletionEvent.PAYMENTS)
    void on(PersonDeletionEvent event) {
        long receipted = jdbc.sql("SELECT count(*) FROM payment WHERE person_id = :id AND receipt_no IS NOT NULL")
                .param("id", event.personId()).query(Long.class).single();
        if (receipted > 0) {
            throw ApiException.rule("This person has payments with receipts on record, so they cannot be deleted. Mark them inactive instead.");
        }
        jdbc.sql("DELETE FROM payment WHERE person_id = :id").param("id", event.personId()).update();
    }
}
