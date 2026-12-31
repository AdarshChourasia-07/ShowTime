package com.showtime.inventory.service;

import com.showtime.common.web.ConflictException;
import com.showtime.inventory.catalog.CatalogClient;
import com.showtime.inventory.catalog.CatalogClient.ShowSeats;
import com.showtime.inventory.realtime.SeatUpdatePublisher;
import com.showtime.inventory.realtime.SeatUpdatePublisher.SeatState;
import com.showtime.inventory.repository.BookedSeatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Seat lifecycle: FREE -> HELD (Redis, with TTL) -> BOOKED (Postgres) -> FREE again on cancellation.
 *
 * Two layers stop double-booking:
 *  1. Redis Lua hold: fast and atomic, so two users can't hold the same seat at the same time.
 *  2. Postgres primary key (show_id, seat_id): even if a hold expired and was re-taken,
 *     only one booking can ever be stored for a seat.
 */
@Service
public class SeatInventoryService {

    public record Availability(long showId, List<Long> held, List<Long> booked) {
    }

    private static final Logger log = LoggerFactory.getLogger(SeatInventoryService.class);

    private final StringRedisTemplate redis;
    private final BookedSeatRepository bookedSeats;
    private final CatalogClient catalog;
    private final SeatUpdatePublisher seatUpdates;
    private final TransactionTemplate tx;

    public SeatInventoryService(StringRedisTemplate redis, BookedSeatRepository bookedSeats, CatalogClient catalog,
                                SeatUpdatePublisher seatUpdates, PlatformTransactionManager transactionManager) {
        this.redis = redis;
        this.bookedSeats = bookedSeats;
        this.catalog = catalog;
        this.seatUpdates = seatUpdates;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public Availability availability(long showId) {
        ShowSeats show = catalog.show(showId);
        List<Long> seatIds = show.seatIds().stream().sorted().toList();
        List<String> owners = redis.opsForValue().multiGet(keys(showId, seatIds));
        List<Long> held = new ArrayList<>();
        for (int i = 0; i < seatIds.size(); i++) {
            if (owners != null && owners.get(i) != null) {
                held.add(seatIds.get(i));
            }
        }
        return new Availability(showId, held, bookedSeats.bookedSeats(showId));
    }

    /** Holds every requested seat for {@code holder} (a booking id), or none of them. */
    public Instant hold(long showId, List<Long> requestedSeats, String holder, Duration ttl) {
        List<Long> seatIds = validate(showId, requestedSeats);

        Long result = redis.execute(RedisScripts.HOLD, keys(showId, seatIds), holder, String.valueOf(ttl.toMillis()));
        if (result != null && result != 0) {
            long seatId = seatIds.get(result.intValue() - 1);
            throw new SeatConflictException(seatId, "Seat " + seatId + " is being booked by someone else");
        }

        // The seat may have been booked earlier by someone whose hold has since gone; check the database.
        List<Long> alreadyBooked = bookedSeats.bookedAmong(showId, seatIds);
        if (!alreadyBooked.isEmpty()) {
            redis.execute(RedisScripts.RELEASE, keys(showId, seatIds), holder);
            throw new SeatConflictException(alreadyBooked.getFirst(), "Seat " + alreadyBooked.getFirst() + " is already booked");
        }

        seatUpdates.publish(showId, SeatState.HELD, seatIds);
        return Instant.now().plus(ttl);
    }

    public void release(long showId, List<Long> seatIds, String holder) {
        Long released = redis.execute(RedisScripts.RELEASE, keys(showId, seatIds), holder);
        if (released != null && released > 0) {
            seatUpdates.publish(showId, SeatState.FREE, seatIds);
        }
    }

    /** Turns a booking's holds into booked seats. Safe to call twice for the same booking. */
    public void confirm(long showId, List<Long> requestedSeats, UUID bookingId) {
        List<Long> seatIds = requestedSeats.stream().filter(Objects::nonNull).distinct().sorted().toList();
        if (bookedSeats.countForBooking(bookingId) == seatIds.size()) {
            return; // already confirmed (retried event)
        }
        String holder = bookingId.toString();
        Long result = redis.execute(RedisScripts.CHECK_NOT_HELD_BY_OTHERS, keys(showId, seatIds), holder);
        if (result != null && result != 0) {
            long seatId = seatIds.get(result.intValue() - 1);
            throw new SeatConflictException(seatId, "Hold expired and seat " + seatId + " was taken by someone else");
        }
        try {
            tx.executeWithoutResult(status -> bookedSeats.insert(showId, seatIds, bookingId));
        } catch (DuplicateKeyException e) {
            throw new SeatConflictException(seatIds.getFirst(), "One of the seats is already booked");
        }
        redis.execute(RedisScripts.RELEASE, keys(showId, seatIds), holder);
        seatUpdates.publish(showId, SeatState.BOOKED, seatIds);
        log.info("Booked {} seats for show {} (booking {})", seatIds.size(), showId, bookingId);
    }

    /** Frees the seats of a cancelled booking. */
    public void releaseBooking(UUID bookingId) {
        List<BookedSeatRepository.Released> released = tx.execute(status -> bookedSeats.deleteForBooking(bookingId));
        if (released != null) {
            released.forEach(r -> seatUpdates.publish(r.showId(), SeatState.FREE, r.seatIds()));
        }
    }

    private List<Long> validate(long showId, List<Long> requestedSeats) {
        List<Long> seatIds = requestedSeats.stream().filter(Objects::nonNull).distinct().sorted().toList();
        if (seatIds.isEmpty() || seatIds.size() > 10) {
            throw new IllegalArgumentException("Select between 1 and 10 seats");
        }
        ShowSeats show = catalog.show(showId);
        if (!show.bookable(Instant.now())) {
            throw new ConflictException("This show is no longer open for booking");
        }
        for (Long seatId : seatIds) {
            if (!show.seatIds().contains(seatId)) {
                throw new IllegalArgumentException("Seat " + seatId + " does not belong to this show's screen");
            }
        }
        return seatIds;
    }

    private static List<String> keys(long showId, List<Long> seatIds) {
        return seatIds.stream().map(id -> RedisScripts.holdKey(showId, id)).toList();
    }
}
