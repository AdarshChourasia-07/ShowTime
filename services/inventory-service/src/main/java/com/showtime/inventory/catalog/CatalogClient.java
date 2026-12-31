package com.showtime.inventory.catalog;

import com.showtime.common.web.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Reads show and seat-layout data from catalog-service. A screen's seats never change for a show,
 * so the result is cached for a minute to avoid a network call on every seat-map refresh.
 */
@Component
public class CatalogClient {

    public record ShowSeats(long showId, String status, OffsetDateTime startsAt, Set<Long> seatIds) {

        public boolean bookable(Instant now) {
            return "SCHEDULED".equals(status) && startsAt.toInstant().isAfter(now);
        }
    }

    private record ShowJson(Long id, String status, OffsetDateTime startsAt, Long screenId) {
    }

    private record SeatJson(Long id) {
    }

    private record LayoutJson(Long screenId, List<SeatJson> seats) {
    }

    private record Cached(ShowSeats value, Instant fetchedAt) {
    }

    private static final Duration TTL = Duration.ofSeconds(60);

    private final RestClient rest;
    private final Map<Long, Cached> cache = new ConcurrentHashMap<>();

    public CatalogClient(@Value("${showtime.catalog-url}") String catalogUrl) {
        this.rest = RestClient.builder().baseUrl(catalogUrl).build();
    }

    public ShowSeats show(long showId) {
        Cached cached = cache.get(showId);
        if (cached != null && cached.fetchedAt().plus(TTL).isAfter(Instant.now())) {
            return cached.value();
        }
        ShowSeats fresh = fetch(showId);
        cache.put(showId, new Cached(fresh, Instant.now()));
        return fresh;
    }

    private ShowSeats fetch(long showId) {
        ShowJson show = rest.get().uri("/api/catalog/shows/{id}", showId)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                    throw new NotFoundException("Show", showId);
                })
                .body(ShowJson.class);
        LayoutJson layout = rest.get().uri("/api/catalog/screens/{id}/layout", show.screenId())
                .retrieve()
                .body(LayoutJson.class);
        Set<Long> seatIds = layout.seats().stream().map(SeatJson::id).collect(Collectors.toUnmodifiableSet());
        return new ShowSeats(showId, show.status(), show.startsAt(), seatIds);
    }
}
