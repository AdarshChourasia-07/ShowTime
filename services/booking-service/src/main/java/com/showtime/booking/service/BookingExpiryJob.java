package com.showtime.booking.service;

import com.showtime.booking.domain.BookingStatus;
import com.showtime.booking.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;

/** Every few seconds, closes bookings whose payment window has passed and frees their seats. */
@Component
public class BookingExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(BookingExpiryJob.class);

    private final BookingRepository bookings;
    private final BookingSaga saga;
    private final Clock clock;

    public BookingExpiryJob(BookingRepository bookings, BookingSaga saga, Clock clock) {
        this.bookings = bookings;
        this.saga = saga;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${showtime.booking.expiry-check-ms}")
    public void expireOverdueBookings() {
        for (UUID id : bookings.findIdsByStatusExpiredBefore(BookingStatus.PENDING_PAYMENT,
                clock.instant().atOffset(ZoneOffset.UTC))) {
            try {
                saga.expire(id);
            } catch (ObjectOptimisticLockingFailureException e) {
                log.info("Booking {} changed while expiring (probably just paid); skipping", id);
            } catch (Exception e) {
                log.warn("Could not expire booking {}: {}", id, e.getMessage());
            }
        }
    }
}
