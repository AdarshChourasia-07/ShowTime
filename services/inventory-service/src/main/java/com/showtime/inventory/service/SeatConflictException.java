package com.showtime.inventory.service;

/** A seat in the request is held by someone else or already booked. Mapped to HTTP 409. */
public class SeatConflictException extends RuntimeException {

    private final long seatId;

    public SeatConflictException(long seatId, String message) {
        super(message);
        this.seatId = seatId;
    }

    public long seatId() {
        return seatId;
    }
}
