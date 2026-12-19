package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.media.ImageVariant;
import com.neelkanthgym.crm.media.MediaDtos.UploadReceipt;
import com.neelkanthgym.crm.media.MediaFolder;
import com.neelkanthgym.crm.media.MediaStorage;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.StaffPrincipal;
import com.neelkanthgym.crm.staff.StaffDtos.StaffResponse;
import com.neelkanthgym.crm.staff.StaffDtos.WebsiteProfileRequest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A staff member's uploaded photo and whether they appear on the website. Allowed for the SuperAdmin, the
 * person themselves (photo only), and website managers who share a location with them.
 */
@Service
@RequiredArgsConstructor
public class StaffPhotoService {

    private static final String ENTITY = "STAFF";

    private final StaffRepository repository;
    private final MediaStorage media;
    private final CurrentUser currentUser;
    private final AuditService audit;

    @Transactional
    public StaffResponse setPhoto(UUID id, UploadReceipt receipt) {
        Staff staff = find(id);
        assertCanChangePhoto(staff);
        String publicId = media.verifyUpload(receipt, MediaFolder.STAFF);
        if (repository.existsByPhotoPublicIdAndIdNot(publicId, id)) {
            throw ApiException.rule("That image is already used by someone else. Please upload it again");
        }
        String displaced = staff.getPhotoPublicId();
        Map<String, Object> before = photoSnapshot(staff);
        staff.setPhotoPublicId(publicId);
        staff.setPhotoUrl(media.url(publicId, ImageVariant.AVATAR));
        repository.saveAndFlush(staff);
        audit.record("STAFF_PHOTO_CHANGED", ENTITY, id, null, before, photoSnapshot(staff));
        if (displaced != null && !displaced.equals(publicId)) {
            media.delete(displaced);
        }
        return StaffResponse.from(staff);
    }

    @Transactional
    public StaffResponse removePhoto(UUID id) {
        Staff staff = find(id);
        assertCanChangePhoto(staff);
        String displaced = staff.getPhotoPublicId();
        Map<String, Object> before = photoSnapshot(staff);
        staff.setPhotoPublicId(null);
        staff.setPhotoUrl(null);
        repository.saveAndFlush(staff);
        audit.record("STAFF_PHOTO_REMOVED", ENTITY, id, null, before, photoSnapshot(staff));
        media.delete(displaced);
        return StaffResponse.from(staff);
    }

    @Transactional
    public StaffResponse updateWebsiteProfile(UUID id, WebsiteProfileRequest req) {
        Staff staff = find(id);
        assertWebsiteManager(staff);
        String title = req.title() == null || req.title().isBlank() ? null : req.title().trim();
        Map<String, Object> before = websiteSnapshot(staff);
        if (req.fullName() != null && !req.fullName().isBlank()) {
            staff.setFullName(req.fullName().trim());
        }
        if (req.showOnWebsite() && (staff.getFullName() == null || staff.getFullName().isBlank())) {
            throw ApiException.rule("Add the person's full name before showing them on the website");
        }
        if (req.owner() != null && req.owner() != staff.isOwner()) {
            if (!currentUser.require().isSuperAdmin()) {
                throw ApiException.forbidden("Only a SuperAdmin can say who the owner is");
            }
            if (req.owner()) {
                // there is one owner: whoever held the title gives it up
                for (Staff previous : repository.findAllByOwnerTrueAndIdNot(id)) {
                    previous.setOwner(false);
                    repository.saveAndFlush(previous);
                    audit.record("STAFF_WEBSITE_CHANGED", ENTITY, previous.getId(), null, Map.of("owner", true), Map.of("owner", false));
                }
            }
            staff.setOwner(req.owner());
        }
        staff.setShowOnWebsite(req.showOnWebsite());
        staff.setWebsiteTitle(title);
        if (req.order() != null) {
            staff.setWebsiteOrder(req.order());
        }
        repository.saveAndFlush(staff);
        audit.record("STAFF_WEBSITE_CHANGED", ENTITY, id, null, before, websiteSnapshot(staff));
        return StaffResponse.from(staff);
    }

    /**
     * Sets the order people appear in on the website: the first id comes first. Each person gets a step of
     * ten, so a person who works at two branches keeps a sensible place in both lists.
     */
    @Transactional
    public void reorderForWebsite(List<UUID> orderedIds) {
        if (orderedIds == null || orderedIds.isEmpty() || orderedIds.size() != new HashSet<>(orderedIds).size()) {
            throw ApiException.rule("Send each person once");
        }
        Map<UUID, Staff> byId = new HashMap<>();
        repository.findAllById(orderedIds).forEach(s -> byId.put(s.getId(), s));
        if (byId.size() != orderedIds.size()) {
            throw ApiException.notFound("Staff member");
        }
        orderedIds.forEach(id -> assertWebsiteManager(byId.get(id)));
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        for (int i = 0; i < orderedIds.size(); i++) {
            Staff s = byId.get(orderedIds.get(i));
            before.put(s.getId().toString(), s.getWebsiteOrder());
            s.setWebsiteOrder((i + 1) * 10);
            after.put(s.getId().toString(), s.getWebsiteOrder());
        }
        repository.saveAllAndFlush(byId.values());
        audit.record("STAFF_WEBSITE_REORDERED", ENTITY, null, null, before, after);
    }

    // ---------------------------------------------------------------- rules

    private void assertCanChangePhoto(Staff staff) {
        StaffPrincipal me = currentUser.require();
        if (me.id().equals(staff.getId())) {
            return;
        }
        assertWebsiteManager(staff);
    }

    private void assertWebsiteManager(Staff staff) {
        StaffPrincipal me = currentUser.require();
        if (me.isSuperAdmin()) {
            return;
        }
        boolean sharesLocation = staff.getLocationIds().stream().anyMatch(me::canAccessLocation);
        if (!me.has(Permission.WEBSITE_MANAGE) || !sharesLocation) {
            throw ApiException.forbidden("You do not have permission to change this person's website details");
        }
    }

    private Staff find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Staff member"));
    }

    private static Map<String, Object> photoSnapshot(Staff s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("photoPublicId", s.getPhotoPublicId());
        m.put("photoUrl", s.getPhotoUrl());
        return m;
    }

    private static Map<String, Object> websiteSnapshot(Staff s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fullName", s.getFullName());
        m.put("showOnWebsite", s.isShowOnWebsite());
        m.put("websiteTitle", s.getWebsiteTitle());
        m.put("websiteOrder", s.getWebsiteOrder());
        m.put("owner", s.isOwner());
        return m;
    }
}
