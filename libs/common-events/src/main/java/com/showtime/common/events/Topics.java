package com.showtime.common.events;

/** Kafka topic names, kept in one place so producers and consumers never drift apart. */
public final class Topics {

    /** Published by catalog-service: show.cancelled. */
    public static final String SHOW_EVENTS = "show.events";

    /** Published by payment-service: payment.succeeded, payment.failed, payment.refunded. */
    public static final String PAYMENT_EVENTS = "payment.events";

    /** Published by booking-service: booking.confirmed, booking.cancelled, booking.expired, refund.requested. */
    public static final String BOOKING_EVENTS = "booking.events";

    private Topics() {
    }
}
