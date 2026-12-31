package com.showtime.common.messaging;

import com.showtime.common.events.EventEnvelope;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox: instead of sending to Kafka directly (which could succeed while the
 * database commit fails, or the other way round), the event is inserted into the service's own
 * {@code outbox} table in the SAME transaction as the business change. {@link OutboxRelay}
 * publishes it to Kafka afterwards. Either both the change and the event happen, or neither.
 */
public class OutboxWriter {

    private final JdbcTemplate jdbc;
    private final EventCodec codec;

    public OutboxWriter(JdbcTemplate jdbc, EventCodec codec) {
        this.jdbc = jdbc;
        this.codec = codec;
    }

    /** Must be called inside the caller's transaction (MANDATORY fails fast if there is none). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void write(String topic, String eventType, String aggregateId, Object payload) {
        EventEnvelope<Object> envelope = EventEnvelope.of(eventType, aggregateId, payload);
        jdbc.update("""
                        insert into outbox (id, topic, message_key, event_type, payload, created_at)
                        values (?, ?, ?, ?, ?, now())
                        """,
                envelope.eventId(), topic, aggregateId, eventType, codec.encode(envelope));
    }
}
