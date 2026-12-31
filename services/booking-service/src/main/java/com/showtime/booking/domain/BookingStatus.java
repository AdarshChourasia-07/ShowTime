package com.showtime.booking.domain;

/**
 * PENDING_PAYMENT --paid--> CONFIRMED --user cancels--> CANCELLED
 *        |  \--payment failed / seats lost--> FAILED
 *        \--payment window closed--> EXPIRED
 */
public enum BookingStatus {
    PENDING_PAYMENT, CONFIRMED, CANCELLED, EXPIRED, FAILED
}
