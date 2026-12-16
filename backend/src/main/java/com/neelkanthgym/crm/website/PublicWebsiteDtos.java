package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.website.GalleryDtos.PublicGalleryImage;
import com.neelkanthgym.crm.website.NoticeDtos.PublicNotice;
import java.util.List;

public final class PublicWebsiteDtos {

    private PublicWebsiteDtos() {
    }

    /** A person in the "Our team" section; `owner` marks the gym owner so the site can show the portrait separately. Deliberately no phone, email, username or id. */
    public record PublicTeamMember(String name, String title, String bio, String photo, String photoLarge, boolean owner) {
    }

    public record PublicGallery(List<PublicGalleryImage> images) {
    }

    public record PublicNotices(List<PublicNotice> notices) {
    }

    public record PublicTeam(List<PublicTeamMember> team) {
    }
}
