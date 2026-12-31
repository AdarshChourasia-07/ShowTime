package com.showtime.common.messaging;

import com.showtime.common.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@AutoConfiguration
public class MessagingAutoConfiguration {

    @Bean
    EventCodec eventCodec(JsonMapper jsonMapper) {
        return new EventCodec(jsonMapper);
    }

    @Bean
    NewTopic showEventsTopic() {
        return new NewTopic(Topics.SHOW_EVENTS, 3, (short) 1);
    }

    @Bean
    NewTopic paymentEventsTopic() {
        return new NewTopic(Topics.PAYMENT_EVENTS, 3, (short) 1);
    }

    @Bean
    NewTopic bookingEventsTopic() {
        return new NewTopic(Topics.BOOKING_EVENTS, 3, (short) 1);
    }

    /** Outbox + idempotency, for services that own a database. Disable with showtime.outbox.enabled=false. */
    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnClass(name = "org.springframework.jdbc.core.JdbcTemplate")
    @ConditionalOnProperty(name = "showtime.outbox.enabled", havingValue = "true", matchIfMissing = true)
    static class OutboxConfiguration {

        @Bean
        OutboxWriter outboxWriter(JdbcTemplate jdbc, EventCodec codec) {
            return new OutboxWriter(jdbc, codec);
        }

        @Bean
        OutboxRelay outboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
                                PlatformTransactionManager transactionManager) {
            return new OutboxRelay(jdbc, kafka, new TransactionTemplate(transactionManager));
        }

        @Bean
        ProcessedEvents processedEvents(JdbcTemplate jdbc) {
            return new ProcessedEvents(jdbc);
        }
    }
}
