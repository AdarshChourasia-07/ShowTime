package com.showtime.common.events;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Events published by booking-service on {@link Topics#BOOKING_EVENTS}. */
public final class BookingEvents {

    private BookingEvents() {
    }

    /** Everything the notification email needs, so the consumer doesn't call back into booking-service. */
    public record BookingConfirmed(UUID bookingId, String userEmail, String userName,
                                   String showTitle, String venueName, String screenName,
                                   OffsetDateTime startsAt, List<String> seats,
                                   BigDecimal total, String ticketCode) {
    }

    public record BookingCancelled(UUID bookingId, String userEmail, String userName,
                                   String showTitle, OffsetDateTime startsAt, List<String> seats,
                                   BigDecimal refundAmount) {
    }

    /** Payment window closed without payment; payment-service cancels the open intent. */
    public record BookingExpired(UUID bookingId, UUID paymentId) {
    }

    /** Saga compensation: give the money back. */
    public record RefundRequested(UUID bookingId, UUID paymentId, String reason) {
    }
}
