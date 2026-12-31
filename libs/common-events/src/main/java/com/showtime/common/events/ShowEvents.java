package com.showtime.common.events;

import java.time.OffsetDateTime;

/** Events published by catalog-service on {@link Topics#SHOW_EVENTS}. */
public final class ShowEvents {

    private ShowEvents() {
    }

    /** A partner or admin cancelled a show: every booking for it must be cancelled and refunded. */
    public record ShowCancelled(long showId, String title, OffsetDateTime startsAt, String cancelledBy) {
    }
}
