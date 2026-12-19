package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.media.MediaDtos.UploadReceipt;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.staff.StaffDtos.StaffResponse;
import com.neelkanthgym.crm.staff.StaffDtos.WebsiteOrderRequest;
import com.neelkanthgym.crm.staff.StaffDtos.WebsiteProfileRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class StaffPhotoController {

    private final StaffPhotoService service;
    private final CurrentUser currentUser;

    @PutMapping("/me/photo")
    public StaffResponse setMyPhoto(@Valid @RequestBody UploadReceipt receipt) {
        return service.setPhoto(currentUser.require().id(), receipt);
    }

    @DeleteMapping("/me/photo")
    public StaffResponse removeMyPhoto() {
        return service.removePhoto(currentUser.require().id());
    }

    @PutMapping("/staff/{id}/photo")
    public StaffResponse setPhoto(@PathVariable UUID id, @Valid @RequestBody UploadReceipt receipt) {
        return service.setPhoto(id, receipt);
    }

    @DeleteMapping("/staff/{id}/photo")
    public StaffResponse removePhoto(@PathVariable UUID id) {
        return service.removePhoto(id);
    }

    @PutMapping("/staff/website-order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorder(@Valid @RequestBody WebsiteOrderRequest request) {
        service.reorderForWebsite(request.staffIds());
    }

    @PutMapping("/staff/{id}/website")
    public StaffResponse updateWebsite(@PathVariable UUID id, @Valid @RequestBody WebsiteProfileRequest request) {
        return service.updateWebsiteProfile(id, request);
    }
}
