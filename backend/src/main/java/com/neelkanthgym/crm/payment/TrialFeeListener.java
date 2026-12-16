package com.neelkanthgym.crm.payment;

import com.neelkanthgym.crm.person.TrialFeeCollectedEvent;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** A paid day pass becomes a normal payment (receipt, cash close, revenue), in the same transaction as the visit. */
@Component
@RequiredArgsConstructor
class TrialFeeListener {

    private final PaymentService payments;

    @EventListener
    void on(TrialFeeCollectedEvent event) {
        payments.record(new PaymentService.NewPayment(event.personId(), event.locationId(), null, PaymentType.TRIAL,
                event.amountPaise(), event.mode(), null, event.collectedBy(), Instant.now(), "Day pass", false, true, null));
    }
}
