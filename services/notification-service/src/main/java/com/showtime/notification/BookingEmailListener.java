package com.showtime.notification;

import com.showtime.common.events.BookingEvents.BookingCancelled;
import com.showtime.common.events.BookingEvents.BookingConfirmed;
import com.showtime.common.events.EventTypes;
import com.showtime.common.events.Topics;
import com.showtime.common.messaging.EventCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Turns booking events into emails. It has no database, so a redelivered event could send a
 * duplicate email; acceptable for notifications (a real system would dedupe in Redis or a table).
 */
@Component
public class BookingEmailListener {

    private static final Logger log = LoggerFactory.getLogger(BookingEmailListener.class);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM yyyy, h:mm a");
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final EventCodec codec;
    private final JavaMailSender mail;
    private final String from;
    private final String frontendUrl;

    public BookingEmailListener(EventCodec codec, JavaMailSender mail,
                                @Value("${showtime.mail-from}") String from,
                                @Value("${showtime.frontend-url}") String frontendUrl) {
        this.codec = codec;
        this.mail = mail;
        this.from = from;
        this.frontendUrl = frontendUrl;
    }

    @KafkaListener(topics = Topics.BOOKING_EVENTS, groupId = "notification-service")
    public void on(String message) {
        String type = codec.header(message).eventType();
        if (EventTypes.BOOKING_CONFIRMED.equals(type)) {
            confirmed(codec.payload(message, BookingConfirmed.class));
        } else if (EventTypes.BOOKING_CANCELLED.equals(type)) {
            cancelled(codec.payload(message, BookingCancelled.class));
        }
    }

    private void confirmed(BookingConfirmed e) {
        send(e.userEmail(), "Your tickets for " + e.showTitle(), """
                Hi %s,

                Your booking is confirmed.

                %s
                %s, %s
                %s
                Seats: %s
                Paid: Rs %s

                Ticket code (show this at the entrance): %s
                Your tickets with QR code: %s/bookings

                Enjoy the show!
                ShowTime
                """.formatted(name(e.userName()), e.showTitle(), e.venueName(), e.screenName(), when(e.startsAt()),
                String.join(", ", e.seats()), e.total(), e.ticketCode(), frontendUrl));
    }

    private void cancelled(BookingCancelled e) {
        send(e.userEmail(), "Booking cancelled: " + e.showTitle(), """
                Hi %s,

                Your booking for %s on %s (seats %s) has been cancelled.
                A refund of Rs %s is on its way.

                ShowTime
                """.formatted(name(e.userName()), e.showTitle(), when(e.startsAt()),
                String.join(", ", e.seats()), e.refundAmount()));
    }

    private void send(String to, String subject, String body) {
        if (to == null || to.isBlank()) {
            log.info("No email address, skipping '{}'", subject);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        mail.send(message);
        log.info("Sent '{}' to {}", subject, to);
    }

    private static String when(OffsetDateTime t) {
        return t == null ? "" : t.atZoneSameInstant(IST).format(WHEN);
    }

    private static String name(String n) {
        return n == null || n.isBlank() ? "there" : n;
    }
}
