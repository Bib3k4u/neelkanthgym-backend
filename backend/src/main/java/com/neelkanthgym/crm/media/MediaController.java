package com.neelkanthgym.crm.media;

import com.neelkanthgym.crm.media.MediaDtos.UploadPurpose;
import com.neelkanthgym.crm.media.MediaDtos.UploadTicket;
import com.neelkanthgym.crm.media.MediaDtos.UploadTicketRequest;
import com.neelkanthgym.crm.security.AccessPolicy;
import com.neelkanthgym.crm.security.Permission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media")
@RequiredArgsConstructor
public class MediaController {

    private final MediaStorage storage;
    private final AccessPolicy access;

    /** Staff photos: any signed-in staff member may ask (who may attach it is checked when they do). Gallery: website managers. */
    @PostMapping("/upload-ticket")
    public UploadTicket uploadTicket(@Valid @RequestBody UploadTicketRequest request) {
        if (request.purpose() == UploadPurpose.GALLERY) {
            access.requirePermission(Permission.WEBSITE_MANAGE);
        }
        return storage.signUpload(request.purpose().folder());
    }
}
