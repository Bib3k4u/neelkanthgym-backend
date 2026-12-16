package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.media.ImageVariant;
import com.neelkanthgym.crm.media.MediaDtos.ImageUrls;
import com.neelkanthgym.crm.media.MediaFolder;
import com.neelkanthgym.crm.media.MediaStorage;
import com.neelkanthgym.crm.website.GalleryDtos.AddGalleryImageRequest;
import com.neelkanthgym.crm.website.GalleryDtos.GalleryImageResponse;
import com.neelkanthgym.crm.website.GalleryDtos.ReorderRequest;
import com.neelkanthgym.crm.website.GalleryDtos.UpdateGalleryImageRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The website photo gallery as the admin console manages it. */
@Service
@RequiredArgsConstructor
public class GalleryService {

    private static final String ENTITY = "GALLERY_IMAGE";

    private final GalleryImageRepository repository;
    private final MediaStorage media;
    private final WebsiteScope scope;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<GalleryImageResponse> list(UUID locationId) {
        return repository.findAllByOrderByPositionAscCreatedAtAsc().stream()
                .filter(g -> scope.canSee(g.getLocationId()))
                .filter(g -> locationId == null || locationId.equals(g.getLocationId()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public GalleryImageResponse add(AddGalleryImageRequest req) {
        scope.requireEdit(req.locationId());
        scope.requireActiveLocation(req.locationId());
        String publicId = media.verifyUpload(req.upload(), MediaFolder.GALLERY);
        if (repository.existsByPublicId(publicId)) {
            throw ApiException.duplicate("That photo is already in the gallery");
        }
        GalleryImage image = new GalleryImage();
        image.setPublicId(publicId);
        image.setWidth(req.width());
        image.setHeight(req.height());
        image.setBytes(req.bytes());
        image.setFormat(req.format() == null ? null : req.format().toLowerCase());
        image.setCaption(blankToNull(req.caption()));
        image.setAltText(blankToNull(req.altText()));
        image.setLocationId(req.locationId());
        image.setPublished(req.published() == null || req.published());
        image.setPosition(repository.maxPosition() + 1);
        repository.saveAndFlush(image);
        audit.record("GALLERY_IMAGE_ADDED", ENTITY, image.getId(), image.getLocationId(), null, snapshot(image));
        return toResponse(image);
    }

    @Transactional
    public GalleryImageResponse update(UUID id, UpdateGalleryImageRequest req) {
        GalleryImage image = find(id);
        scope.requireEdit(image.getLocationId());
        scope.requireEdit(req.locationId()); // moving a photo needs rights on where it lands, too
        scope.requireActiveLocation(req.locationId());
        Map<String, Object> before = snapshot(image);
        image.setCaption(blankToNull(req.caption()));
        image.setAltText(blankToNull(req.altText()));
        image.setLocationId(req.locationId());
        image.setPublished(req.published());
        repository.saveAndFlush(image);
        audit.record("GALLERY_IMAGE_UPDATED", ENTITY, id, image.getLocationId(), before, snapshot(image));
        return toResponse(image);
    }

    /**
     * Puts the listed photos in the given order. They take over the same set of positions they held before,
     * so photos that were not listed (other branches, hidden by a filter) keep their place.
     */
    @Transactional
    public List<GalleryImageResponse> reorder(ReorderRequest req) {
        List<UUID> ids = req.ids().stream().distinct().toList();
        Map<UUID, GalleryImage> byId = new LinkedHashMap<>();
        repository.findAllByIdIn(ids).forEach(g -> byId.put(g.getId(), g));
        if (byId.size() != ids.size()) {
            throw ApiException.notFound("Photo");
        }
        byId.values().forEach(g -> scope.requireEdit(g.getLocationId()));
        List<Integer> positions = byId.values().stream().map(GalleryImage::getPosition).sorted().toList();
        List<GalleryImage> changed = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            GalleryImage g = byId.get(ids.get(i));
            if (g.getPosition() != positions.get(i)) {
                g.setPosition(positions.get(i));
                changed.add(g);
            }
        }
        repository.saveAllAndFlush(changed);
        if (!changed.isEmpty()) {
            audit.record("GALLERY_REORDERED", ENTITY, null, null, null, Map.of("ids", ids));
        }
        return ids.stream().map(byId::get).map(this::toResponse).toList();
    }

    @Transactional
    public void delete(UUID id) {
        GalleryImage image = find(id);
        scope.requireEdit(image.getLocationId());
        Map<String, Object> before = snapshot(image);
        repository.delete(image);
        repository.flush();
        audit.record("GALLERY_IMAGE_DELETED", ENTITY, id, image.getLocationId(), before, null);
        media.delete(image.getPublicId());
    }

    // ---------------------------------------------------------------- helpers

    static ImageUrls urlsOf(MediaStorage media, String publicId) {
        return new ImageUrls(media.url(publicId, ImageVariant.THUMB), media.url(publicId, ImageVariant.MEDIUM),
                media.url(publicId, ImageVariant.FULL));
    }

    private GalleryImageResponse toResponse(GalleryImage g) {
        return new GalleryImageResponse(g.getId(), urlsOf(media, g.getPublicId()), g.getCaption(), g.getAltText(),
                g.getLocationId(), g.getPosition(), g.isPublished(), g.getWidth(), g.getHeight(), g.getBytes(),
                g.getFormat(), scope.canEdit(g.getLocationId()), g.getCreatedAt(), g.getVersion());
    }

    private GalleryImage find(UUID id) {
        GalleryImage image = repository.findById(id).orElseThrow(() -> ApiException.notFound("Photo"));
        if (!scope.canSee(image.getLocationId())) {
            throw ApiException.notFound("Photo");
        }
        return image;
    }

    private static Map<String, Object> snapshot(GalleryImage g) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("publicId", g.getPublicId());
        m.put("caption", g.getCaption());
        m.put("altText", g.getAltText());
        m.put("locationId", g.getLocationId());
        m.put("published", g.isPublished());
        m.put("position", g.getPosition());
        return m;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
