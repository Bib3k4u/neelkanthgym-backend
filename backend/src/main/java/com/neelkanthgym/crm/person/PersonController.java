package com.neelkanthgym.crm.person;

import com.neelkanthgym.crm.common.web.PageResponse;
import com.neelkanthgym.crm.person.PersonDtos.CreatePersonRequest;
import com.neelkanthgym.crm.person.PersonDtos.FollowUpRequest;
import com.neelkanthgym.crm.person.PersonDtos.NoteRequest;
import com.neelkanthgym.crm.person.PersonDtos.PersonDetail;
import com.neelkanthgym.crm.person.PersonDtos.PersonSummary;
import com.neelkanthgym.crm.person.PersonDtos.PhoneLookup;
import com.neelkanthgym.crm.person.PersonDtos.StageRequest;
import com.neelkanthgym.crm.person.PersonDtos.TransferRequest;
import com.neelkanthgym.crm.person.PersonDtos.TrialRequest;
import com.neelkanthgym.crm.person.PersonDtos.UpdatePersonRequest;
import com.neelkanthgym.crm.staff.StaffDirectory.StaffRef;
import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/api/v1/people")
@RequiredArgsConstructor
public class PersonController {

    private static final String CAN_VIEW = "hasAnyAuthority('MEMBER_VIEW', 'MEMBER_VIEW_ASSIGNED')";
    private static final String CAN_ADD = "hasAnyAuthority('MEMBER_CREATE', 'LEAD_MANAGE')";
    private static final String CAN_EDIT = "hasAnyAuthority('MEMBER_UPDATE', 'LEAD_MANAGE')";

    private final PersonService service;

    @GetMapping
    @PreAuthorize(CAN_VIEW)
    public PageResponse<PersonSummary> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID locationId,
            @RequestParam(required = false) PersonStage stage,
            @RequestParam(required = false) UUID trainerId,
            @RequestParam(required = false) LeadSource source,
            @RequestParam(required = false) Boolean followUpDue,
            @RequestParam(required = false) MembershipStanding standing,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate expiryFrom,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate expiryTo,
            @RequestParam(required = false) UUID planId,
            @RequestParam(required = false) PersonService.Sort_ sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return service.search(q, locationId, stage, trainerId, source, followUpDue, standing, expiryFrom, expiryTo, planId, sort, page, size);
    }

    @GetMapping("/by-phone")
    @PreAuthorize("hasAnyAuthority('MEMBER_VIEW', 'MEMBER_CREATE', 'LEAD_MANAGE')")
    public PhoneLookup byPhone(@RequestParam String phone) {
        return service.lookupByPhone(phone);
    }

    @GetMapping("/trainer-options")
    @PreAuthorize("hasAnyAuthority('MEMBER_CREATE', 'MEMBER_UPDATE', 'LEAD_MANAGE')")
    public List<StaffRef> trainerOptions(@RequestParam UUID locationId) {
        return service.trainerOptions(locationId);
    }

    @GetMapping("/{id}")
    @PreAuthorize(CAN_VIEW)
    public PersonDetail get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CAN_ADD)
    public PersonDetail create(@Valid @RequestBody CreatePersonRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(CAN_EDIT)
    public PersonDetail update(@PathVariable UUID id, @Valid @RequestBody UpdatePersonRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('MEMBER_DELETE')")
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    @PutMapping("/{id}/follow-up")
    @PreAuthorize(CAN_EDIT)
    public PersonDetail followUp(@PathVariable UUID id, @Valid @RequestBody FollowUpRequest request) {
        return service.setFollowUp(id, request);
    }

    @PostMapping("/{id}/trials")
    @PreAuthorize(CAN_EDIT)
    public PersonDetail recordTrial(@PathVariable UUID id, @Valid @RequestBody TrialRequest request) {
        return service.recordTrial(id, request);
    }

    @PostMapping("/{id}/stage")
    @PreAuthorize("hasAuthority('MEMBER_UPDATE')")
    public PersonDetail changeStage(@PathVariable UUID id, @Valid @RequestBody StageRequest request) {
        return service.changeStage(id, request);
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasAuthority('MEMBER_TRANSFER')")
    public PersonDetail transfer(@PathVariable UUID id, @Valid @RequestBody TransferRequest request) {
        return service.transfer(id, request);
    }

    @PostMapping("/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CAN_EDIT)
    public PersonDetail addNote(@PathVariable UUID id, @Valid @RequestBody NoteRequest request) {
        return service.addNote(id, request);
    }
}
