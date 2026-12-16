package com.neelkanthgym.crm.membership;

import com.neelkanthgym.crm.person.PersonDeletionEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Memberships (and their extensions) go with the person; payments were already cleared or refused before this runs. */
@Component
@RequiredArgsConstructor
class MembershipsOnPersonDeletion {

    private final JdbcClient jdbc;

    @EventListener
    @Order(PersonDeletionEvent.MEMBERSHIPS)
    void on(PersonDeletionEvent event) {
        jdbc.sql("DELETE FROM membership_extension WHERE membership_id IN (SELECT id FROM membership WHERE person_id = :id)")
                .param("id", event.personId()).update();
        jdbc.sql("DELETE FROM membership WHERE person_id = :id").param("id", event.personId()).update();
    }
}
