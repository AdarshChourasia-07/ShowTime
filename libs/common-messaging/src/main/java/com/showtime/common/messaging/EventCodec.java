package com.showtime.common.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.showtime.common.events.EventEnvelope;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/** Turns {@link EventEnvelope}s into JSON strings for Kafka and back. */
public class EventCodec {

    /** Just the routing fields of an envelope, read before we know the payload type. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Header(UUID eventId, String eventType, String aggregateId) {
    }

    private final JsonMapper mapper;

    public EventCodec(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public String encode(EventEnvelope<?> envelope) {
        return mapper.writeValueAsString(envelope);
    }

    public Header header(String json) {
        return mapper.readValue(json, Header.class);
    }

    public <T> T payload(String json, Class<T> payloadType) {
        JavaType type = mapper.getTypeFactory().constructParametricType(EventEnvelope.class, payloadType);
        EventEnvelope<T> envelope = mapper.readValue(json, type);
        return envelope.payload();
    }
}
