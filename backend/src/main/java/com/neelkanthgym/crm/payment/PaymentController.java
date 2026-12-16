package com.neelkanthgym.crm.payment;

import com.neelkanthgym.crm.payment.PaymentDtos.PaymentList;
import com.neelkanthgym.crm.payment.PaymentDtos.ReceiptDetail;
import com.neelkanthgym.crm.payment.PaymentDtos.VoidRequest;
import com.neelkanthgym.crm.person.PaymentMode;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService service;

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('PAYMENT_VIEW')")
    public PaymentList list(
            @RequestParam(required = false) UUID locationId,
            @RequestParam(required = false) UUID personId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) PaymentMode mode,
            @RequestParam(required = false) UUID collectedBy,
            @RequestParam(required = false) PaymentType type,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean legacy,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return service.list(new PaymentService.Filter(locationId, personId, from, to, mode, collectedBy, type, q, legacy), page, size);
    }

    @GetMapping("/payments/{id}")
    @PreAuthorize("hasAuthority('PAYMENT_VIEW')")
    public ReceiptDetail receipt(@PathVariable UUID id) {
        return service.receipt(id);
    }

    @PostMapping("/payments/{id}/void")
    @PreAuthorize("hasAuthority('PAYMENT_VOID')")
    public ReceiptDetail voidPayment(@PathVariable UUID id, @Valid @RequestBody VoidRequest request) {
        return service.voidPayment(id, request.reason());
    }
}
