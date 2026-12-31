package com.showtime.inventory.config;

import com.showtime.inventory.realtime.SeatUpdatePublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final SeatUpdatePublisher seatUpdates;
    private final String[] allowedOrigins;

    public WebSocketConfig(SeatUpdatePublisher seatUpdates,
                           @Value("${showtime.websocket.allowed-origins}") String[] allowedOrigins) {
        this.seatUpdates = seatUpdates;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(seatUpdates, "/ws/seats").setAllowedOrigins(allowedOrigins);
    }
}
