package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.common.web.PageResponse;
import com.neelkanthgym.crm.security.Role;
import com.neelkanthgym.crm.staff.StaffDtos.CreateStaffRequest;
import com.neelkanthgym.crm.staff.StaffDtos.StaffResponse;
import com.neelkanthgym.crm.staff.StaffDtos.UpdateSelfProfileRequest;
import com.neelkanthgym.crm.staff.StaffDtos.UpdateStaffAccessRequest;
import com.neelkanthgym.crm.staff.StaffDtos.UpdateStaffProfileRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService service;

    // ---- the signed-in person

    @GetMapping("/me")
    public StaffResponse me() {
        return service.me();
    }

    @PutMapping("/me/profile")
    public StaffResponse updateMyProfile(@Valid @RequestBody UpdateSelfProfileRequest request) {
        return service.updateSelf(request);
    }

    // ---- staff administration

    @GetMapping("/staff")
    @PreAuthorize("hasAuthority('STAFF_VIEW')")
    public PageResponse<StaffResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) UUID locationId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return service.search(q, role, locationId, active, page, size);
    }

    /** A staff member may always read themselves; otherwise STAFF_VIEW is checked in the service. */
    @GetMapping("/staff/{id}")
    public StaffResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    public StaffResponse create(@Valid @RequestBody CreateStaffRequest request) {
        return service.create(request);
    }

    @PutMapping("/staff/{id}/profile")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    public StaffResponse updateProfile(@PathVariable UUID id, @Valid @RequestBody UpdateStaffProfileRequest request) {
        return service.updateProfile(id, request);
    }

    @PutMapping("/staff/{id}/access")
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    public StaffResponse updateAccess(@PathVariable UUID id, @Valid @RequestBody UpdateStaffAccessRequest request) {
        return service.updateAccess(id, request);
    }

    @DeleteMapping("/staff/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('STAFF_MANAGE')")
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
