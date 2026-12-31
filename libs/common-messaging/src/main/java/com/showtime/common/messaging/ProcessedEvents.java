package com.showtime.common.messaging;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

/**
 * Idempotent consumer: Kafka may deliver the same event more than once.
 * Call {@link #firstTime} inside the listener's transaction; if it returns false the event was
 * already handled and must be skipped. If the transaction rolls back, the mark rolls back too.
 */
public class ProcessedEvents {

    private final JdbcTemplate jdbc;

    public ProcessedEvents(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean firstTime(UUID eventId, String consumer) {
        int inserted = jdbc.update("""
                        insert into processed_event (event_id, consumer, processed_at)
                        values (?, ?, now())
                        on conflict do nothing
                        """,
                eventId, consumer);
        return inserted == 1;
    }
}
