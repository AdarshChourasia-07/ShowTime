package com.showtime.booking.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A booking and its state machine. Every state change goes through a method here,
 * so an illegal transition (e.g. confirming an expired booking) fails loudly.
 */
@Entity
@Table(name = "booking")
public class Booking {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "user_email")
    private String userEmail;

    @Column(name = "user_name")
    private String userName;

    @Column(name = "show_id", nullable = false)
    private long showId;

    @Column(name = "show_title", nullable = false)
    private String showTitle;

    @Column(name = "venue_name", nullable = false)
    private String venueName;

    @Column(name = "screen_name", nullable = false)
    private String screenName;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", nullable = false, length = 20)
    private RefundStatus refundStatus;

    @Column(nullable = false)
    private BigDecimal total;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "ticket_code")
    private String ticketCode;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Version
    private long version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "booking_seat", joinColumns = @JoinColumn(name = "booking_id"))
    @OrderBy("label")
    private List<BookingSeat> seats = new ArrayList<>();

    protected Booking() {
    }

    public Booking(UUID id, String userId, String userEmail, String userName,
                   long showId, String showTitle, String venueName, String screenName, OffsetDateTime startsAt,
                   List<BookingSeat> seats, UUID paymentId, Instant now, Duration paymentWindow) {
        this.id = id;
        this.userId = userId;
        this.userEmail = userEmail;
        this.userName = userName;
        this.showId = showId;
        this.showTitle = showTitle;
        this.venueName = venueName;
        this.screenName = screenName;
        this.startsAt = startsAt;
        this.seats.addAll(seats);
        this.total = seats.stream().map(BookingSeat::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
        this.paymentId = paymentId;
        this.status = BookingStatus.PENDING_PAYMENT;
        this.refundStatus = RefundStatus.NONE;
        this.createdAt = at(now);
        this.updatedAt = this.createdAt;
        this.expiresAt = at(now.plus(paymentWindow));
    }

    public void confirm(String ticketCode, Instant now) {
        require(BookingStatus.PENDING_PAYMENT);
        this.status = BookingStatus.CONFIRMED;
        this.ticketCode = ticketCode;
        touch(now);
    }

    /** Payment failed, or payment succeeded but the seats could no longer be booked. */
    public void fail(Instant now) {
        require(BookingStatus.PENDING_PAYMENT);
        this.status = BookingStatus.FAILED;
        touch(now);
    }

    public void expire(Instant now) {
        require(BookingStatus.PENDING_PAYMENT);
        this.status = BookingStatus.EXPIRED;
        touch(now);
    }

    public boolean isExpired(Instant now) {
        return status == BookingStatus.PENDING_PAYMENT && expiresAt.toInstant().isBefore(now);
    }

    /** The user cancels a confirmed booking; allowed until {@code cutoff} before the show. */
    public void cancel(Instant now, Duration cutoff) {
        require(BookingStatus.CONFIRMED);
        if (startsAt.toInstant().minus(cutoff).isBefore(now)) {
            throw new IllegalStateException("Bookings can't be cancelled less than " + cutoff.toHours() + " hours before the show");
        }
        this.status = BookingStatus.CANCELLED;
        this.ticketCode = null;
        requestRefund(now);
    }

    /** The venue cancelled the whole show: no cut-off applies, the customer is always refunded. */
    public void cancelByVenue(Instant now) {
        require(BookingStatus.CONFIRMED);
        this.status = BookingStatus.CANCELLED;
        this.ticketCode = null;
        requestRefund(now);
    }

    /** Saga compensation. Returns true only the first time, so the refund event is published once. */
    public boolean requestRefund(Instant now) {
        if (refundStatus != RefundStatus.NONE || paymentId == null) {
            return false;
        }
        this.refundStatus = RefundStatus.REQUESTED;
        touch(now);
        return true;
    }

    public void markRefunded(Instant now) {
        this.refundStatus = RefundStatus.REFUNDED;
        touch(now);
    }

    public List<Long> seatIds() {
        return seats.stream().map(BookingSeat::getSeatId).toList();
    }

    public List<String> seatLabels() {
        return seats.stream().map(BookingSeat::getLabel).toList();
    }

    private void require(BookingStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Booking " + id + " is " + status + ", expected " + expected);
        }
    }

    private void touch(Instant now) {
        this.updatedAt = at(now);
    }

    private static OffsetDateTime at(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    public UUID getId() { return id; }
    public String getUserId() { return userId; }
    public String getUserEmail() { return userEmail; }
    public String getUserName() { return userName; }
    public long getShowId() { return showId; }
    public String getShowTitle() { return showTitle; }
    public String getVenueName() { return venueName; }
    public String getScreenName() { return screenName; }
    public OffsetDateTime getStartsAt() { return startsAt; }
    public BookingStatus getStatus() { return status; }
    public RefundStatus getRefundStatus() { return refundStatus; }
    public BigDecimal getTotal() { return total; }
    public UUID getPaymentId() { return paymentId; }
    public String getTicketCode() { return ticketCode; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public List<BookingSeat> getSeats() { return seats; }
}
