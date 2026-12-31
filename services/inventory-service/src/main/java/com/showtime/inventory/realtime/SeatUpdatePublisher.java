package com.showtime.inventory.realtime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Live seat map. The browser opens ws://host:8082/ws/seats?showId=42 and receives a small JSON
 * message every time seats for that show are held, released or booked.
 *
 * Sessions live in this instance's memory. With several inventory instances you would fan out
 * through Redis pub/sub so every instance can notify its own clients.
 */
@Component
public class SeatUpdatePublisher extends TextWebSocketHandler {

    public enum SeatState { HELD, FREE, BOOKED }

    private record SeatUpdate(long showId, SeatState state, List<Long> seatIds) {
    }

    private static final Logger log = LoggerFactory.getLogger(SeatUpdatePublisher.class);

    private final Map<Long, Set<WebSocketSession>> sessionsByShow = new ConcurrentHashMap<>();
    private final JsonMapper json;

    public SeatUpdatePublisher(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        Long showId = showId(session);
        if (showId == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        // Decorator makes sends thread-safe and drops slow clients instead of blocking everyone.
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(session, 5_000, 64 * 1024);
        session.getAttributes().put("safe", safe);
        sessionsByShow.computeIfAbsent(showId, id -> ConcurrentHashMap.newKeySet()).add(safe);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long showId = showId(session);
        Object safe = session.getAttributes().get("safe");
        if (showId != null && safe != null) {
            Set<WebSocketSession> sessions = sessionsByShow.get(showId);
            if (sessions != null) {
                sessions.remove(safe);
            }
        }
    }

    public void publish(long showId, SeatState state, List<Long> seatIds) {
        Set<WebSocketSession> sessions = sessionsByShow.get(showId);
        if (sessions == null || sessions.isEmpty() || seatIds.isEmpty()) {
            return;
        }
        TextMessage message = new TextMessage(json.writeValueAsString(new SeatUpdate(showId, state, seatIds)));
        for (WebSocketSession session : sessions) {
            try {
                if (session.isOpen()) {
                    session.sendMessage(message);
                }
            } catch (Exception e) {
                log.debug("Dropping WebSocket session {}: {}", session.getId(), e.getMessage());
                sessions.remove(session);
            }
        }
    }

    private static Long showId(WebSocketSession session) {
        if (session.getUri() == null) {
            return null;
        }
        String value = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst("showId");
        try {
            return value == null ? null : Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
