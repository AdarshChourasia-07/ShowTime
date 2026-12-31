package com.showtime.common.events;

import java.math.BigDecimal;
import java.util.UUID;

/** Events published by payment-service on {@link Topics#PAYMENT_EVENTS}. */
public final class PaymentEvents {

    private PaymentEvents() {
    }

    public record PaymentSucceeded(UUID paymentId, UUID bookingId, BigDecimal amount) {
    }

    public record PaymentFailed(UUID paymentId, UUID bookingId, String reason) {
    }

    public record PaymentRefunded(UUID paymentId, UUID bookingId, BigDecimal amount) {
    }
}
