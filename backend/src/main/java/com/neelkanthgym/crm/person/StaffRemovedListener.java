package com.neelkanthgym.crm.person;

import com.neelkanthgym.crm.security.StaffRemovedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** When a trainer is removed, the people assigned to them become unassigned instead of pointing at nobody. */
@Component
@RequiredArgsConstructor
class StaffRemovedListener {

    private final JdbcClient jdbc;

    @EventListener
    void onStaffRemoved(StaffRemovedEvent event) {
        jdbc.sql("UPDATE person SET assigned_trainer_id = NULL WHERE assigned_trainer_id = :id")
                .param("id", event.staffId()).update();
    }
}
