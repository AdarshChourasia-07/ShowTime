package com.showtime.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/** A seat in a booking, with the price frozen at booking time. */
@Embeddable
public class BookingSeat {

    @Column(name = "seat_id", nullable = false)
    private long seatId;

    @Column(name = "seat_label", nullable = false, length = 10)
    private String label;

    @Column(nullable = false, length = 20)
    private String category;

    @Column(nullable = false)
    private BigDecimal price;

    protected BookingSeat() {
    }

    public BookingSeat(long seatId, String label, String category, BigDecimal price) {
        this.seatId = seatId;
        this.label = label;
        this.category = category;
        this.price = price;
    }

    public long getSeatId() { return seatId; }
    public String getLabel() { return label; }
    public String getCategory() { return category; }
    public BigDecimal getPrice() { return price; }
}
