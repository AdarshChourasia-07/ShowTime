package com.showtime.payment.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    private static final Instant NOW = Instant.parse("2030-01-01T10:00:00Z");

    private Payment newPayment() {
        return new Payment(UUID.randomUUID(), "user-1", new BigDecimal("650"), NOW.plus(Duration.ofMinutes(10)), NOW);
    }

    @Test
    void paymentWindowClosesAfterExpiry() {
        Payment p = newPayment();
        assertThat(p.windowClosed(NOW.plus(Duration.ofMinutes(5)))).isFalse();
        assertThat(p.windowClosed(NOW.plus(Duration.ofMinutes(11)))).isTrue();
    }

    @Test
    void onlySucceededPaymentsCanBeRefunded() {
        Payment p = newPayment();
        assertThatThrownBy(() -> p.refund(NOW)).isInstanceOf(IllegalStateException.class);
        p.succeed("ref", NOW);
        p.refund(NOW);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    void cannotPayTwice() {
        Payment p = newPayment();
        p.succeed("ref", NOW);
        assertThatThrownBy(() -> p.succeed("ref2", NOW)).isInstanceOf(IllegalStateException.class);
    }
}
