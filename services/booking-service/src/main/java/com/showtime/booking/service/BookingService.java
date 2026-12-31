package com.showtime.booking.service;

import com.showtime.booking.api.BookingDtos.BookingResponse;
import com.showtime.booking.api.BookingDtos.CreateBookingRequest;
import com.showtime.booking.api.BookingDtos.TicketCheck;
import com.showtime.booking.client.CatalogClient;
import com.showtime.booking.client.CatalogClient.SeatJson;
import com.showtime.booking.client.CatalogClient.ShowJson;
import com.showtime.booking.client.InventoryClient;
import com.showtime.booking.client.PaymentClient;
import com.showtime.booking.client.SeatUnavailableException;
import com.showtime.booking.domain.Booking;
import com.showtime.booking.domain.BookingSeat;
import com.showtime.booking.domain.BookingStatus;
import com.showtime.booking.repository.BookingRepository;
import com.showtime.common.events.BookingEvents.BookingCancelled;
import com.showtime.common.events.BookingEvents.RefundRequested;
import com.showtime.common.events.EventTypes;
import com.showtime.common.events.Topics;
import com.showtime.common.messaging.OutboxWriter;
import com.showtime.common.web.ConflictException;
import com.showtime.common.web.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Creating a booking is a short orchestration:
 *   1. price the seats from catalog-service
 *   2. hold them in inventory-service (atomic, 10 minutes)
 *   3. open a payment intent in payment-service
 *   4. store the booking as PENDING_PAYMENT
 * If step 3 or 4 fails, the hold from step 2 is released (compensation).
 * The rest of the saga is driven by payment events (see BookingSaga).
 */
@Service
public class BookingService {

    private static final int MAX_SEATS = 10;

    private final BookingRepository bookings;
    private final CatalogClient catalog;
    private final InventoryClient inventory;
    private final PaymentClient payments;
    private final OutboxWriter outbox;
    private final TicketCodes ticketCodes;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final Duration paymentWindow;
    private final Duration cancelCutoff;

    public BookingService(BookingRepository bookings, CatalogClient catalog, InventoryClient inventory,
                          PaymentClient payments, OutboxWriter outbox, TicketCodes ticketCodes,
                          PlatformTransactionManager transactionManager, Clock clock,
                          @Value("${showtime.booking.payment-window}") Duration paymentWindow,
                          @Value("${showtime.booking.cancel-cutoff}") Duration cancelCutoff) {
        this.bookings = bookings;
        this.catalog = catalog;
        this.inventory = inventory;
        this.payments = payments;
        this.outbox = outbox;
        this.ticketCodes = ticketCodes;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.paymentWindow = paymentWindow;
        this.cancelCutoff = cancelCutoff;
    }

    public BookingResponse create(CreateBookingRequest request, CurrentUser user) {
        Instant now = clock.instant();
        List<Long> seatIds = request.seatIds().stream().filter(Objects::nonNull).distinct().sorted().toList();
        if (seatIds.isEmpty() || seatIds.size() > MAX_SEATS) {
            throw new IllegalArgumentException("Select between 1 and " + MAX_SEATS + " seats");
        }

        ShowJson show = catalog.show(request.showId());
        if (!"SCHEDULED".equals(show.status()) || !show.startsAt().toInstant().isAfter(now)) {
            throw new ConflictException("This show is no longer open for booking");
        }
        Map<Long, SeatJson> layout = catalog.layout(show.screenId()).seats().stream()
                .collect(Collectors.toMap(SeatJson::id, Function.identity()));
        List<BookingSeat> lines = new ArrayList<>();
        for (Long seatId : seatIds) {
            SeatJson seat = layout.get(seatId);
            if (seat == null) {
                throw new IllegalArgumentException("Seat " + seatId + " is not part of this show");
            }
            BigDecimal price = show.prices().get(seat.category());
            if (price == null) {
                throw new IllegalStateException("No price for " + seat.category() + " seats");
            }
            lines.add(new BookingSeat(seatId, seat.label(), seat.category(), price));
        }

        UUID bookingId = UUID.randomUUID();
        try {
            inventory.hold(show.id(), seatIds, bookingId, paymentWindow);
        } catch (SeatUnavailableException e) {
            String label = e.seatId() != null && layout.containsKey(e.seatId()) ? layout.get(e.seatId()).label() : "A seat";
            throw new ConflictException(label + " was just taken by someone else. Please pick another seat.");
        }

        try {
            BigDecimal total = lines.stream().map(BookingSeat::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
            UUID paymentId = payments.createIntent(bookingId, user.id(), total, now.plus(paymentWindow));
            Booking booking = new Booking(bookingId, user.id(), user.email(), user.name(), show.id(),
                    show.content().title(), show.venue().name(), show.screenName(), show.startsAt(),
                    lines, paymentId, now, paymentWindow);
            return tx.execute(status -> BookingResponse.of(bookings.save(booking)));
        } catch (RuntimeException e) {
            inventory.releaseQuietly(show.id(), seatIds, bookingId); // compensate step 2
            throw e;
        }
    }

    public BookingResponse get(UUID id, CurrentUser user) {
        Booking booking = find(id);
        if (!user.admin() && !booking.getUserId().equals(user.id())) {
            throw new AccessDeniedException("Not your booking");
        }
        return BookingResponse.of(booking);
    }

    public List<BookingResponse> mine(CurrentUser user) {
        return bookings.findTop50ByUserIdOrderByCreatedAtDesc(user.id()).stream().map(BookingResponse::of).toList();
    }

    /** Cancel a confirmed booking: free the seats, request a refund, notify the user. All or nothing. */
    public BookingResponse cancel(UUID id, CurrentUser user) {
        return tx.execute(status -> {
            Booking booking = find(id);
            if (!booking.getUserId().equals(user.id())) {
                throw new AccessDeniedException("Not your booking");
            }
            if (booking.getStatus() != BookingStatus.CONFIRMED) {
                throw new ConflictException("Only confirmed bookings can be cancelled");
            }
            try {
                booking.cancel(clock.instant(), cancelCutoff);
            } catch (IllegalStateException e) {
                throw new ConflictException(e.getMessage());
            }
            outbox.write(Topics.BOOKING_EVENTS, EventTypes.REFUND_REQUESTED, id.toString(),
                    new RefundRequested(id, booking.getPaymentId(), "Cancelled by customer"));
            outbox.write(Topics.BOOKING_EVENTS, EventTypes.BOOKING_CANCELLED, id.toString(),
                    new BookingCancelled(id, booking.getUserEmail(), booking.getUserName(), booking.getShowTitle(),
                            booking.getStartsAt(), booking.seatLabels(), booking.getTotal()));
            inventory.releaseBooking(id); // if this fails, the whole cancellation rolls back
            return BookingResponse.of(booking);
        });
    }

    /** Used at the venue gate: is this QR code a real, confirmed ticket? */
    public TicketCheck verifyTicket(String code) {
        return ticketCodes.verify(code)
                .flatMap(bookings::findById)
                .map(b -> b.getStatus() == BookingStatus.CONFIRMED
                        ? new TicketCheck(true, "Valid ticket", b.getId(), b.getShowTitle(), b.getStartsAt(), b.seatLabels())
                        : new TicketCheck(false, "Booking is " + b.getStatus(), b.getId(), b.getShowTitle(),
                        b.getStartsAt(), b.seatLabels()))
                .orElse(TicketCheck.invalid("Not a genuine ShowTime ticket"));
    }

    private Booking find(UUID id) {
        return bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking", id));
    }
}
