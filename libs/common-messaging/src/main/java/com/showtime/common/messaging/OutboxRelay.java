package com.showtime.common.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Polls the outbox table and publishes unsent events to Kafka.
 * {@code FOR UPDATE SKIP LOCKED} lets several instances of a service run the relay at once
 * without sending the same row twice. Delivery is at-least-once, so consumers must be idempotent
 * (see {@link ProcessedEvents}).
 */
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private record Row(UUID id, String topic, String key, String payload) {
    }

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate tx;

    public OutboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.tx = tx;
    }

    @Scheduled(fixedDelayString = "${showtime.outbox.poll-interval-ms:500}")
    public void publishPending() {
        tx.executeWithoutResult(status -> {
            List<Row> rows = jdbc.query("""
                            select id, topic, message_key, payload from outbox
                            where published_at is null
                            order by created_at
                            limit 50
                            for update skip locked
                            """,
                    (rs, i) -> new Row(rs.getObject("id", UUID.class), rs.getString("topic"),
                            rs.getString("message_key"), rs.getString("payload")));

            for (Row row : rows) {
                try {
                    kafka.send(row.topic(), row.key(), row.payload()).get(5, TimeUnit.SECONDS);
                    jdbc.update("update outbox set published_at = now() where id = ?", row.id());
                } catch (Exception e) {
                    // Keep the rest for the next run; order per key is preserved because we stop here.
                    log.warn("Outbox publish failed for {}, will retry: {}", row.id(), e.getMessage());
                    break;
                }
            }
        });
    }
}
