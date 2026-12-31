package com.showtime.common.events;

/** The {@code eventType} values carried inside {@link EventEnvelope}. */
public final class EventTypes {

    public static final String SHOW_CANCELLED = "show.cancelled";

    public static final String PAYMENT_SUCCEEDED = "payment.succeeded";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";

    public static final String BOOKING_CONFIRMED = "booking.confirmed";
    public static final String BOOKING_CANCELLED = "booking.cancelled";
    public static final String BOOKING_EXPIRED = "booking.expired";
    public static final String REFUND_REQUESTED = "refund.requested";

    private EventTypes() {
    }
}
