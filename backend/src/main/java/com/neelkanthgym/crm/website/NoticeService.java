package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.website.NoticeDtos.NoticeRequest;
import com.neelkanthgym.crm.website.NoticeDtos.NoticeResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Announcements shown on the website. Publishing is a deliberate act and always recorded. */
@Service
@RequiredArgsConstructor
public class NoticeService {

    private static final String ENTITY = "NOTICE";

    private final NoticeRepository repository;
    private final WebsiteScope scope;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final BusinessClock clock;

    @Transactional(readOnly = true)
    public List<NoticeResponse> list(UUID locationId, NoticeStatus status) {
        var me = currentUser.require();
        List<UUID> mine = me.locationIds().stream().toList();
        return repository.findVisible(me.isSuperAdmin(), mine.isEmpty() ? List.of(new UUID(0, 0)) : mine).stream()
                .filter(n -> locationId == null || locationId.equals(n.getLocationId()))
                .filter(n -> status == null || NoticeStatus.of(n, clock.today()) == status)
                .limit(300)
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public NoticeResponse create(NoticeRequest req) {
        scope.requireEdit(req.locationId());
        scope.requireActiveLocation(req.locationId());
        Notice notice = new Notice();
        apply(notice, req);
        if (Boolean.TRUE.equals(req.published())) {
            markPublished(notice);
        }
        repository.saveAndFlush(notice);
        audit.record("NOTICE_CREATED", ENTITY, notice.getId(), notice.getLocationId(), null, snapshot(notice));
        if (notice.isPublished()) {
            audit.record("NOTICE_PUBLISHED", ENTITY, notice.getId(), notice.getLocationId(), null, snapshot(notice));
        }
        return toResponse(notice);
    }

    @Transactional
    public NoticeResponse update(UUID id, NoticeRequest req) {
        Notice notice = find(id);
        scope.requireEdit(notice.getLocationId());
        scope.requireEdit(req.locationId());
        scope.requireActiveLocation(req.locationId());
        Map<String, Object> before = snapshot(notice);
        apply(notice, req);
        repository.saveAndFlush(notice);
        audit.record("NOTICE_UPDATED", ENTITY, id, notice.getLocationId(), before, snapshot(notice));
        return toResponse(notice);
    }

    @Transactional
    public NoticeResponse publish(UUID id) {
        Notice notice = find(id);
        scope.requireEdit(notice.getLocationId());
        if (!notice.isPublished()) {
            Map<String, Object> before = snapshot(notice);
            markPublished(notice);
            repository.saveAndFlush(notice);
            audit.record("NOTICE_PUBLISHED", ENTITY, id, notice.getLocationId(), before, snapshot(notice));
        }
        return toResponse(notice);
    }

    @Transactional
    public NoticeResponse unpublish(UUID id) {
        Notice notice = find(id);
        scope.requireEdit(notice.getLocationId());
        if (notice.isPublished()) {
            Map<String, Object> before = snapshot(notice);
            notice.setPublished(false);
            repository.saveAndFlush(notice);
            audit.record("NOTICE_UNPUBLISHED", ENTITY, id, notice.getLocationId(), before, snapshot(notice));
        }
        return toResponse(notice);
    }

    @Transactional
    public void delete(UUID id) {
        Notice notice = find(id);
        scope.requireEdit(notice.getLocationId());
        Map<String, Object> before = snapshot(notice);
        repository.delete(notice);
        audit.record("NOTICE_DELETED", ENTITY, id, notice.getLocationId(), before, null);
    }

    // ---------------------------------------------------------------- helpers

    private void apply(Notice n, NoticeRequest req) {
        if (req.endsOn() != null && req.endsOn().isBefore(req.startsOn())) {
            throw ApiException.rule("The last day cannot be before the first day");
        }
        n.setTitle(req.title().trim());
        n.setBody(req.body().trim());
        n.setKind(req.kind());
        n.setStartsOn(req.startsOn());
        n.setEndsOn(req.endsOn());
        n.setLocationId(req.locationId());
    }

    private void markPublished(Notice n) {
        n.setPublished(true);
        n.setPublishedAt(Instant.now());
        n.setPublishedBy(currentUser.idOrNull());
    }

    private NoticeResponse toResponse(Notice n) {
        return new NoticeResponse(n.getId(), n.getTitle(), n.getBody(), n.getKind(), n.getStartsOn(), n.getEndsOn(),
                n.getLocationId(), n.isPublished(), NoticeStatus.of(n, clock.today()), n.getPublishedAt(),
                scope.canEdit(n.getLocationId()), n.getCreatedAt(), n.getUpdatedAt(), n.getVersion());
    }

    private Notice find(UUID id) {
        Notice n = repository.findById(id).orElseThrow(() -> ApiException.notFound("Notice"));
        if (!scope.canSee(n.getLocationId())) {
            throw ApiException.notFound("Notice");
        }
        return n;
    }

    private static Map<String, Object> snapshot(Notice n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", n.getTitle());
        m.put("body", n.getBody());
        m.put("kind", n.getKind());
        m.put("startsOn", n.getStartsOn());
        m.put("endsOn", n.getEndsOn());
        m.put("locationId", n.getLocationId());
        m.put("published", n.isPublished());
        return m;
    }
}
