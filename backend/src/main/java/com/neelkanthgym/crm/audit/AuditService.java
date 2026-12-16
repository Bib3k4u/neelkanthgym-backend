package com.neelkanthgym.crm.audit;

import com.neelkanthgym.crm.common.util.UuidV7;
import com.neelkanthgym.crm.common.web.RequestIdFilter;
import com.neelkanthgym.crm.security.CurrentUser;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Append-only audit trail. Written in the caller's transaction, so an action and its audit row
 * commit or roll back together. Snapshots should be plain maps/records, never JPA entities.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final CurrentUser currentUser;

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(String action, String entityType, UUID entityId, UUID locationId, Object before,
            Object after) {
        recordAs(currentUser.idOrNull(), action, entityType, entityId, locationId, before, after);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void recordAs(UUID actorId, String action, String entityType, UUID entityId, UUID locationId,
            Object before, Object after) {
        jdbc.sql("""
                INSERT INTO audit_log (id, actor_id, action, entity_type, entity_id, location_id,
                                       before_state, after_state, request_id)
                VALUES (:id, :actor, :action, :type, :entityId, :locationId,
                        CAST(:before AS jsonb), CAST(:after AS jsonb), :requestId)
                """)
                .param("id", UuidV7.next())
                .param("actor", actorId)
                .param("action", action)
                .param("type", entityType)
                .param("entityId", entityId)
                .param("locationId", locationId)
                .param("before", before == null ? null : json.writeValueAsString(before))
                .param("after", after == null ? null : json.writeValueAsString(after))
                .param("requestId", MDC.get(RequestIdFilter.MDC_KEY))
                .update();
    }
}
