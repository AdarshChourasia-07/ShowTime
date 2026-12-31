package com.showtime.booking.service;

import com.showtime.booking.client.InventoryClient;
import com.showtime.booking.client.SeatUnavailableException;
import com.showtime.booking.domain.Booking;
import com.showtime.booking.domain.BookingStatus;
import com.showtime.booking.repository.BookingRepository;
import com.showtime.common.events.BookingEvents.BookingCancelled;
import com.showtime.common.events.BookingEvents.BookingConfirmed;
import com.showtime.common.events.BookingEvents.BookingExpired;
import com.showtime.common.events.BookingEvents.RefundRequested;
import com.showtime.common.events.EventTypes;
import com.showtime.common.events.PaymentEvents.PaymentFailed;
import com.showtime.common.events.PaymentEvents.PaymentRefunded;
import com.showtime.common.events.PaymentEvents.PaymentSucceeded;
import com.showtime.common.events.ShowEvents.ShowCancelled;
import com.showtime.common.events.Topics;
import com.showtime.common.messaging.OutboxWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Reacts to payment outcomes and to the payment window closing. Each method runs in one
 * transaction together with the outbox write, so state and published events never disagree.
 */
@Service
public class BookingSaga {

    private static final Logger log = LoggerFactory.getLogger(BookingSaga.class);

    private final BookingRepository bookings;
    private final InventoryClient inventory;
    private final OutboxWriter outbox;
    private final TicketCodes ticketCodes;
    private final Clock clock;

    public BookingSaga(BookingRepository bookings, InventoryClient inventory, OutboxWriter outbox,
                       TicketCodes ticketCodes, Clock clock) {
        this.bookings = bookings;
        this.inventory = inventory;
        this.outbox = outbox;
        this.ticketCodes = ticketCodes;
        this.clock = clock;
    }

    @Transactional
    public void onPaymentSucceeded(PaymentSucceeded event) {
        Booking booking = bookings.findById(event.bookingId()).orElse(null);
        if (booking == null) {
            log.warn("Payment {} for unknown booking {}", event.paymentId(), event.bookingId());
            return;
        }
        Instant now = clock.instant();
        switch (booking.getStatus()) {
            case PENDING_PAYMENT -> {
                try {
                    inventory.confirm(booking.getShowId(), booking.seatIds(), booking.getId());
                } catch (SeatUnavailableException e) {
                    // Paid, but the seats are gone (hold expired and someone else booked them): refund.
                    log.warn("Booking {} paid but seats lost: {}", booking.getId(), e.getMessage());
                    booking.fail(now);
                    requestRefund(booking, now, "Seats no longer available");
                    return;
                }
                booking.confirm(ticketCodes.issue(booking.getId()), now);
                outbox.write(Topics.BOOKING_EVENTS, EventTypes.BOOKING_CONFIRMED, booking.getId().toString(),
                        new BookingConfirmed(booking.getId(), booking.getUserEmail(), booking.getUserName(),
                                booking.getShowTitle(), booking.getVenueName(), booking.getScreenName(),
                                booking.getStartsAt(), booking.seatLabels(), booking.getTotal(),
                                booking.getTicketCode()));
                log.info("Booking {} confirmed", booking.getId());
            }
            // Money arrived after the booking expired or was cancelled: give it back.
            case EXPIRED, CANCELLED, FAILED -> requestRefund(booking, now, "Payment received after booking " + booking.getStatus());
            case CONFIRMED -> log.debug("Booking {} already confirmed", booking.getId());
        }
    }

    @Transactional
    public void onPaymentFailed(PaymentFailed event) {
        bookings.findById(event.bookingId())
                .filter(b -> b.getStatus() == BookingStatus.PENDING_PAYMENT)
                .ifPresent(booking -> {
                    booking.fail(clock.instant());
                    inventory.releaseQuietly(booking.getShowId(), booking.seatIds(), booking.getId());
                    log.info("Booking {} failed: {}", booking.getId(), event.reason());
                });
    }

    @Transactional
    public void onPaymentRefunded(PaymentRefunded event) {
        bookings.findById(event.bookingId()).ifPresent(b -> b.markRefunded(clock.instant()));
    }

    /** Called by the expiry job for each booking whose payment window has closed. */
    @Transactional
    public void expire(UUID bookingId) {
        Booking booking = bookings.findById(bookingId).orElse(null);
        Instant now = clock.instant();
        if (booking == null || !booking.isExpired(now)) {
            return; // paid or changed in the meantime
        }
        booking.expire(now);
        outbox.write(Topics.BOOKING_EVENTS, EventTypes.BOOKING_EXPIRED, bookingId.toString(),
                new BookingExpired(bookingId, booking.getPaymentId()));
        inventory.releaseQuietly(booking.getShowId(), booking.seatIds(), bookingId);
        log.info("Booking {} expired", bookingId);
    }

    /**
     * The venue cancelled a show. Confirmed bookings are cancelled and refunded (and the customer is
     * emailed); bookings still waiting for payment are failed and their holds released.
     */
    @Transactional
    public void onShowCancelled(ShowCancelled event) {
        Instant now = clock.instant();
        List<Booking> affected = bookings.findByShowIdAndStatusIn(event.showId(),
                List.of(BookingStatus.CONFIRMED, BookingStatus.PENDING_PAYMENT));
        for (Booking booking : affected) {
            if (booking.getStatus() == BookingStatus.CONFIRMED) {
                booking.cancelByVenue(now);
                outbox.write(Topics.BOOKING_EVENTS, EventTypes.REFUND_REQUESTED, booking.getId().toString(),
                        new RefundRequested(booking.getId(), booking.getPaymentId(), "Show cancelled by the venue"));
                outbox.write(Topics.BOOKING_EVENTS, EventTypes.BOOKING_CANCELLED, booking.getId().toString(),
                        new BookingCancelled(booking.getId(), booking.getUserEmail(), booking.getUserName(),
                                booking.getShowTitle(), booking.getStartsAt(), booking.seatLabels(), booking.getTotal()));
                inventory.releaseBooking(booking.getId());
            } else {
                booking.fail(now);
                inventory.releaseQuietly(booking.getShowId(), booking.seatIds(), booking.getId());
            }
        }
        log.info("Show {} cancelled by {}: {} bookings cancelled", event.showId(), event.cancelledBy(), affected.size());
    }

    private void requestRefund(Booking booking, Instant now, String reason) {
        if (booking.requestRefund(now)) {
            outbox.write(Topics.BOOKING_EVENTS, EventTypes.REFUND_REQUESTED, booking.getId().toString(),
                    new RefundRequested(booking.getId(), booking.getPaymentId(), reason));
        }
    }
}
