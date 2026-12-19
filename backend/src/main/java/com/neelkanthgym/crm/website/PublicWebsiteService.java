package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.BusinessClock;
import com.neelkanthgym.crm.location.Location;
import com.neelkanthgym.crm.location.LocationRepository;
import com.neelkanthgym.crm.media.ImageVariant;
import com.neelkanthgym.crm.media.MediaStorage;
import com.neelkanthgym.crm.security.Role;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.staff.StaffRepository;
import com.neelkanthgym.crm.website.GalleryDtos.PublicGalleryImage;
import com.neelkanthgym.crm.website.NoticeDtos.PublicNotice;
import com.neelkanthgym.crm.website.PublicWebsiteDtos.PublicTeamMember;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only content for the public website. Nothing here may ever expose member data or internal ids. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicWebsiteService {

    private final GalleryImageRepository gallery;
    private final NoticeRepository notices;
    private final StaffRepository staff;
    private final LocationRepository locations;
    private final MediaStorage media;
    private final BusinessClock clock;

    public List<PublicGalleryImage> gallery(String locationCode) {
        UUID branch = resolve(locationCode);
        Map<UUID, String> codes = codes();
        return gallery.findAllByPublishedTrueOrderByPositionAscCreatedAtAsc().stream()
                .filter(g -> branch == null || g.getLocationId() == null || g.getLocationId().equals(branch))
                .map(g -> new PublicGalleryImage(GalleryService.urlsOf(media, g.getPublicId()), g.getCaption(),
                        g.getAltText(), g.getWidth(), g.getHeight(), codes.get(g.getLocationId())))
                .toList();
    }

    public List<PublicNotice> notices(String locationCode) {
        UUID branch = resolve(locationCode);
        Map<UUID, String> codes = codes();
        return notices.findLive(clock.today()).stream()
                .filter(n -> branch == null || n.getLocationId() == null || n.getLocationId().equals(branch))
                .map(n -> new PublicNotice(n.getId(), n.getTitle(), n.getBody(), n.getKind(), n.getStartsOn(),
                        n.getEndsOn(), codes.get(n.getLocationId())))
                .toList();
    }

    /** The owner (the one person marked as such, who works at every branch) appears for every branch. */
    public List<PublicTeamMember> team(String locationCode) {
        UUID branch = resolve(locationCode);
        return staff.findAllByShowOnWebsiteTrueAndActiveTrueOrderByWebsiteOrderAscFullNameAsc().stream()
                .filter(s -> s.getFullName() != null && !s.getFullName().isBlank())
                .filter(s -> branch == null || s.isOwner() || s.getLocationIds().contains(branch))
                .sorted(java.util.Comparator.comparing((Staff s) -> !s.isOwner())) // the owner always leads; the sort is stable
                .map(this::toMember)
                .toList();
    }

    private PublicTeamMember toMember(Staff s) {
        String small = s.getPhotoPublicId() != null ? media.url(s.getPhotoPublicId(), ImageVariant.AVATAR) : s.getPhotoUrl();
        String large = s.getPhotoPublicId() != null ? media.url(s.getPhotoPublicId(), ImageVariant.PORTRAIT) : s.getPhotoUrl();
        return new PublicTeamMember(s.getFullName().trim(), s.getWebsiteTitle(), s.getBio(), small, large,
                s.isOwner());
    }

    private UUID resolve(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return locations.findByCodeIgnoreCase(code.trim()).map(Location::getId)
                .orElseThrow(() -> ApiException.notFound("Branch"));
    }

    private Map<UUID, String> codes() {
        return locations.findAll().stream().collect(Collectors.toMap(Location::getId, Location::getCode, (a, b) -> a));
    }
}
