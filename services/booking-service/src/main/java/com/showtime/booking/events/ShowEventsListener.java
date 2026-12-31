package com.showtime.booking.events;

import com.showtime.booking.service.BookingSaga;
import com.showtime.common.events.EventTypes;
import com.showtime.common.events.ShowEvents.ShowCancelled;
import com.showtime.common.events.Topics;
import com.showtime.common.messaging.EventCodec;
import com.showtime.common.messaging.EventCodec.Header;
import com.showtime.common.messaging.ProcessedEvents;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Consumes show.events from catalog-service: a cancelled show cancels and refunds its bookings. */
@Component
public class ShowEventsListener {

    private static final String CONSUMER = "booking-service";

    private final EventCodec codec;
    private final ProcessedEvents processed;
    private final BookingSaga saga;

    public ShowEventsListener(EventCodec codec, ProcessedEvents processed, BookingSaga saga) {
        this.codec = codec;
        this.processed = processed;
        this.saga = saga;
    }

    @KafkaListener(topics = Topics.SHOW_EVENTS, groupId = CONSUMER)
    @Transactional
    public void on(String message) {
        Header header = codec.header(message);
        if (EventTypes.SHOW_CANCELLED.equals(header.eventType()) && processed.firstTime(header.eventId(), CONSUMER)) {
            saga.onShowCancelled(codec.payload(message, ShowCancelled.class));
        }
    }
}
