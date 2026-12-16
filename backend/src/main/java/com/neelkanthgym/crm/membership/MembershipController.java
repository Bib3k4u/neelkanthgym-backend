package com.neelkanthgym.crm.membership;

import com.neelkanthgym.crm.membership.MembershipDtos.ExtendRequest;
import com.neelkanthgym.crm.membership.MembershipDtos.MembershipView;
import com.neelkanthgym.crm.membership.MembershipDtos.SaleQuote;
import com.neelkanthgym.crm.membership.MembershipDtos.SaleResult;
import com.neelkanthgym.crm.membership.MembershipDtos.SellRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class MembershipController {

    private final MembershipService service;

    @GetMapping("/people/{personId}/memberships")
    @PreAuthorize("hasAnyAuthority('MEMBER_VIEW', 'MEMBER_VIEW_ASSIGNED')")
    public List<MembershipView> list(@PathVariable UUID personId) {
        return service.forPerson(personId);
    }

    @GetMapping("/people/{personId}/sale-quote")
    @PreAuthorize("hasAuthority('MEMBERSHIP_SELL')")
    public SaleQuote quote(@PathVariable UUID personId, @RequestParam UUID planId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate) {
        return service.quote(personId, planId, startDate);
    }

    @PostMapping("/people/{personId}/memberships")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('MEMBERSHIP_SELL')")
    public SaleResult sell(@PathVariable UUID personId, @Valid @RequestBody SellRequest request) {
        return service.sell(personId, request);
    }

    @PostMapping("/memberships/{id}/extend")
    @PreAuthorize("hasAuthority('MEMBERSHIP_EXTEND')")
    public MembershipView extend(@PathVariable UUID id, @Valid @RequestBody ExtendRequest request) {
        return service.extend(id, request);
    }
}
