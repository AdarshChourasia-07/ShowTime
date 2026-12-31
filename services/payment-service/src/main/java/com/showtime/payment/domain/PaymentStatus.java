package com.showtime.payment.domain;

/** PENDING -> SUCCEEDED -> REFUNDED, or PENDING -> FAILED / CANCELLED. */
public enum PaymentStatus {
    PENDING, SUCCEEDED, FAILED, CANCELLED, REFUNDED
}
