package com.showtime.booking.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    private static final Instant NOW = Instant.parse("2030-01-01T10:00:00Z");
    private static final OffsetDateTime SHOW_START = OffsetDateTime.of(2030, 1, 5, 19, 0, 0, 0, ZoneOffset.UTC);

    private Booking newBooking() {
        return new Booking(UUID.randomUUID(), "user-1", "u@x.com", "User", 7L, "Movie", "Venue", "Audi 1",
                SHOW_START,
                List.of(new BookingSeat(1L, "A1", "REGULAR", new BigDecimal("250")),
                        new BookingSeat(2L, "G1", "PREMIUM", new BigDecimal("400"))),
                UUID.randomUUID(), NOW, Duration.ofMinutes(10));
    }

    @Test
    void newBookingWaitsForPaymentAndTotalsSeatPrices() {
        Booking b = newBooking();
        assertThat(b.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(b.getTotal()).isEqualByComparingTo("650");
        assertThat(b.getExpiresAt().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
    }

    @Test
    void expiresOnlyAfterPaymentWindow() {
        Booking b = newBooking();
        assertThat(b.isExpired(NOW.plus(Duration.ofMinutes(9)))).isFalse();
        assertThat(b.isExpired(NOW.plus(Duration.ofMinutes(11)))).isTrue();
    }

    @Test
    void cannotConfirmAnExpiredBooking() {
        Booking b = newBooking();
        b.expire(NOW.plus(Duration.ofMinutes(11)));
        assertThatThrownBy(() -> b.confirm("code", NOW)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cancelRequestsRefundOnceAndClearsTicket() {
        Booking b = newBooking();
        b.confirm("ST1.x.y", NOW);
        b.cancel(NOW, Duration.ofHours(2));

        assertThat(b.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(b.getRefundStatus()).isEqualTo(RefundStatus.REQUESTED);
        assertThat(b.getTicketCode()).isNull();
        assertThat(b.requestRefund(NOW)).isFalse(); // second request is a no-op
    }

    @Test
    void venueCancellationIgnoresCutoffAndRefunds() {
        Booking b = newBooking();
        b.confirm("ST1.x.y", NOW);
        b.cancelByVenue(SHOW_START.toInstant().minus(Duration.ofMinutes(30)));
        assertThat(b.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(b.getRefundStatus()).isEqualTo(RefundStatus.REQUESTED);
    }

    @Test
    void cannotCancelCloseToShowtime() {
        Booking b = newBooking();
        b.confirm("ST1.x.y", NOW);
        Instant oneHourBefore = SHOW_START.toInstant().minus(Duration.ofHours(1));
        assertThatThrownBy(() -> b.cancel(oneHourBefore, Duration.ofHours(2)))
                .isInstanceOf(IllegalStateException.class);
    }
}
