package com.showtime.payment.api;

import com.showtime.payment.domain.Payment;
import com.showtime.payment.domain.PaymentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record CreatePaymentRequest(@NotNull UUID bookingId, @NotBlank String userId,
                                       @NotNull @PositiveOrZero BigDecimal amount, @NotNull Instant expiresAt) {
    }

    public enum MockOutcome { SUCCESS, FAILURE }

    /** What the user picked on the MockPay checkout page. A real gateway would call our webhook instead. */
    public record MockPayRequest(@NotNull MockOutcome outcome) {
    }

    public record PaymentResponse(UUID id, UUID bookingId, BigDecimal amount, PaymentStatus status,
                                  String provider, String providerRef, String failureReason,
                                  OffsetDateTime expiresAt, OffsetDateTime createdAt) {

        public static PaymentResponse of(Payment p) {
            return new PaymentResponse(p.getId(), p.getBookingId(), p.getAmount(), p.getStatus(), p.getProvider(),
                    p.getProviderRef(), p.getFailureReason(), p.getExpiresAt(), p.getCreatedAt());
        }
    }
}
