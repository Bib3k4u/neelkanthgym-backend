package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.website.PublicWebsiteDtos.PublicGallery;
import com.neelkanthgym.crm.website.PublicWebsiteDtos.PublicNotices;
import com.neelkanthgym.crm.website.PublicWebsiteDtos.PublicTeam;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * What the public website reads. No sign-in, GET only, short browser/CDN cache so a new notice shows within a
 * minute. Pass {@code location=LNX} for one branch (its own content plus everything shown for every branch).
 */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
public class PublicWebsiteController {

    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofSeconds(60))
            .staleWhileRevalidate(Duration.ofSeconds(300)).cachePublic();

    private final PublicWebsiteService service;

    @GetMapping("/gallery")
    public ResponseEntity<PublicGallery> gallery(@RequestParam(required = false) String location) {
        return ResponseEntity.ok().cacheControl(CACHE).body(new PublicGallery(service.gallery(location)));
    }

    @GetMapping("/notices")
    public ResponseEntity<PublicNotices> notices(@RequestParam(required = false) String location) {
        return ResponseEntity.ok().cacheControl(CACHE).body(new PublicNotices(service.notices(location)));
    }

    @GetMapping("/team")
    public ResponseEntity<PublicTeam> team(@RequestParam(required = false) String location) {
        return ResponseEntity.ok().cacheControl(CACHE).body(new PublicTeam(service.team(location)));
    }
}
