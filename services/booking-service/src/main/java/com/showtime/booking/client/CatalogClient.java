package com.showtime.booking.client;

import com.showtime.common.web.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** Show details and seat layout from catalog-service, used to price a booking. */
@Component
public class CatalogClient {

    public record ContentJson(String title) {
    }

    public record VenueJson(String name) {
    }

    public record ShowJson(Long id, String status, OffsetDateTime startsAt, ContentJson content, VenueJson venue,
                           Long screenId, String screenName, Map<String, BigDecimal> prices) {
    }

    public record SeatJson(Long id, String label, String category) {
    }

    public record LayoutJson(Long screenId, List<SeatJson> seats) {
    }

    private final RestClient rest;

    public CatalogClient(@Value("${showtime.catalog-url}") String catalogUrl) {
        this.rest = RestClient.builder().baseUrl(catalogUrl).build();
    }

    public ShowJson show(long showId) {
        return rest.get().uri("/api/catalog/shows/{id}", showId)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                    throw new NotFoundException("Show", showId);
                })
                .body(ShowJson.class);
    }

    public LayoutJson layout(long screenId) {
        return rest.get().uri("/api/catalog/screens/{id}/layout", screenId).retrieve().body(LayoutJson.class);
    }
}
