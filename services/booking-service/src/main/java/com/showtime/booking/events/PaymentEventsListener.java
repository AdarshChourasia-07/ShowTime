package com.showtime.booking.events;

import com.showtime.booking.service.BookingSaga;
import com.showtime.common.events.EventTypes;
import com.showtime.common.events.PaymentEvents.PaymentFailed;
import com.showtime.common.events.PaymentEvents.PaymentRefunded;
import com.showtime.common.events.PaymentEvents.PaymentSucceeded;
import com.showtime.common.events.Topics;
import com.showtime.common.messaging.EventCodec;
import com.showtime.common.messaging.EventCodec.Header;
import com.showtime.common.messaging.ProcessedEvents;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes payment.events. The "processed" mark and the business change commit together,
 * so a redelivered event is skipped and a failed one is retried as a whole.
 */
@Component
public class PaymentEventsListener {

    private static final String CONSUMER = "booking-service";

    private final EventCodec codec;
    private final ProcessedEvents processed;
    private final BookingSaga saga;

    public PaymentEventsListener(EventCodec codec, ProcessedEvents processed, BookingSaga saga) {
        this.codec = codec;
        this.processed = processed;
        this.saga = saga;
    }

    @KafkaListener(topics = Topics.PAYMENT_EVENTS, groupId = CONSUMER)
    @Transactional
    public void on(String message) {
        Header header = codec.header(message);
        if (!processed.firstTime(header.eventId(), CONSUMER)) {
            return;
        }
        switch (header.eventType()) {
            case EventTypes.PAYMENT_SUCCEEDED -> saga.onPaymentSucceeded(codec.payload(message, PaymentSucceeded.class));
            case EventTypes.PAYMENT_FAILED -> saga.onPaymentFailed(codec.payload(message, PaymentFailed.class));
            case EventTypes.PAYMENT_REFUNDED -> saga.onPaymentRefunded(codec.payload(message, PaymentRefunded.class));
            default -> { /* not for us */ }
        }
    }
}
