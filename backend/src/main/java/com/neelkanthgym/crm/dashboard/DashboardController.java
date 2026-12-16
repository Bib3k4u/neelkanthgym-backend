package com.neelkanthgym.crm.dashboard;

import com.neelkanthgym.crm.dashboard.DashboardDtos.Summary;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService service;

    @GetMapping
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    public Summary summary(@RequestParam(required = false) UUID locationId, @RequestParam(required = false) Integer expiringDays,
            @RequestParam(required = false) com.neelkanthgym.crm.person.PaymentMode mode) {
        return service.summary(locationId, expiringDays, mode);
    }
}
