package com.showtime.payment.events;

import com.showtime.common.events.BookingEvents.BookingExpired;
import com.showtime.common.events.BookingEvents.RefundRequested;
import com.showtime.common.events.EventTypes;
import com.showtime.common.events.Topics;
import com.showtime.common.messaging.EventCodec;
import com.showtime.common.messaging.EventCodec.Header;
import com.showtime.common.messaging.ProcessedEvents;
import com.showtime.payment.service.PaymentService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BookingEventsListener {

    private static final String CONSUMER = "payment-service";

    private final EventCodec codec;
    private final ProcessedEvents processed;
    private final PaymentService payments;

    public BookingEventsListener(EventCodec codec, ProcessedEvents processed, PaymentService payments) {
        this.codec = codec;
        this.processed = processed;
        this.payments = payments;
    }

    @KafkaListener(topics = Topics.BOOKING_EVENTS, groupId = CONSUMER)
    @Transactional
    public void on(String message) {
        Header header = codec.header(message);
        switch (header.eventType()) {
            case EventTypes.REFUND_REQUESTED -> {
                if (processed.firstTime(header.eventId(), CONSUMER)) {
                    RefundRequested e = codec.payload(message, RefundRequested.class);
                    payments.refund(e.bookingId(), e.reason());
                }
            }
            case EventTypes.BOOKING_EXPIRED -> {
                if (processed.firstTime(header.eventId(), CONSUMER)) {
                    payments.cancelForExpiredBooking(codec.payload(message, BookingExpired.class).bookingId());
                }
            }
            default -> { /* confirmed / cancelled emails are notification-service's job */ }
        }
    }
}
