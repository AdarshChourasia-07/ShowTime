package com.showtime.booking.client;

/** inventory-service answered 409: a seat is held by someone else or already booked. */
public class SeatUnavailableException extends RuntimeException {

    private final Long seatId;

    public SeatUnavailableException(Long seatId, String message) {
        super(message);
        this.seatId = seatId;
    }

    public Long seatId() {
        return seatId;
    }
}
