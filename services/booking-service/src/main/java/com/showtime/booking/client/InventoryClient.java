package com.showtime.booking.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Calls inventory-service's internal API to hold, release and confirm seats. */
@Component
public class InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    private final RestClient rest;

    public InventoryClient(@Value("${showtime.inventory-url}") String inventoryUrl) {
        this.rest = RestClient.builder().baseUrl(inventoryUrl).build();
    }

    public void hold(long showId, List<Long> seatIds, UUID bookingId, Duration ttl) {
        post("/internal/inventory/holds", Map.of(
                "showId", showId, "seatIds", seatIds, "holder", bookingId.toString(),
                "ttlSeconds", ttl.toSeconds()));
    }

    /** Best effort: the hold also expires on its own in Redis. */
    public void releaseQuietly(long showId, List<Long> seatIds, UUID bookingId) {
        try {
            post("/internal/inventory/holds/release", Map.of(
                    "showId", showId, "seatIds", seatIds, "holder", bookingId.toString()));
        } catch (Exception e) {
            log.warn("Could not release hold for booking {} (it will expire by itself): {}", bookingId, e.getMessage());
        }
    }

    public void confirm(long showId, List<Long> seatIds, UUID bookingId) {
        post("/internal/inventory/bookings/confirm", Map.of(
                "showId", showId, "seatIds", seatIds, "bookingId", bookingId.toString()));
    }

    public void releaseBooking(UUID bookingId) {
        rest.post().uri("/internal/inventory/bookings/{id}/release", bookingId).retrieve().toBodilessEntity();
    }

    private void post(String path, Map<String, Object> body) {
        try {
            rest.post().uri(path).body(body).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Conflict e) {
            // Error body is a ProblemDetail JSON: {"detail": "...", "seatId": 17, ...}
            Map<?, ?> problem = e.getResponseBodyAs(Map.class);
            Long seatId = problem != null && problem.get("seatId") instanceof Number n ? n.longValue() : null;
            throw new SeatUnavailableException(seatId, detail(problem, "Seat no longer available"));
        } catch (HttpClientErrorException.BadRequest e) {
            throw new IllegalArgumentException(detail(e.getResponseBodyAs(Map.class), "Invalid seat selection"));
        }
    }

    private static String detail(Map<?, ?> problem, String fallback) {
        return problem != null && problem.get("detail") instanceof String d ? d : fallback;
    }
}
