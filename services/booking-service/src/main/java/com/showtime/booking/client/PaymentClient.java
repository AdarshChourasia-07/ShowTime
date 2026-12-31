package com.showtime.booking.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Creates payment intents in payment-service. */
@Component
public class PaymentClient {

    private record PaymentJson(UUID id, String status) {
    }

    private final RestClient rest;

    public PaymentClient(@Value("${showtime.payment-url}") String paymentUrl) {
        this.rest = RestClient.builder().baseUrl(paymentUrl).build();
    }

    /** Idempotent on bookingId: calling twice returns the same payment. */
    public UUID createIntent(UUID bookingId, String userId, BigDecimal amount, Instant expiresAt) {
        PaymentJson payment = rest.post().uri("/internal/payments")
                .body(Map.of("bookingId", bookingId.toString(), "userId", userId,
                        "amount", amount, "expiresAt", expiresAt.toString()))
                .retrieve()
                .body(PaymentJson.class);
        if (payment == null || payment.id() == null) {
            throw new IllegalStateException("Payment service returned no payment id");
        }
        return payment.id();
    }
}
