package com.showtime.catalog.service;

import com.showtime.catalog.domain.Content;
import com.showtime.catalog.domain.Screen;
import com.showtime.catalog.domain.SeatCategory;
import com.showtime.catalog.domain.Show;
import com.showtime.catalog.repository.ContentRepository;
import com.showtime.catalog.repository.ScreenRepository;
import com.showtime.catalog.repository.ShowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Demo mode only (showtime.demo.enabled=true): keeps every screen scheduled for the next 7 days
 * at 10:00, 14:00 and 19:00 local time, so a fresh or long-running demo always has shows to book.
 * Runs at startup and every night. Slots that already have a show (or would overlap one) are skipped.
 */
@Component
@ConditionalOnProperty(name = "showtime.demo.enabled", havingValue = "true")
public class DemoShowScheduler {

    private static final Logger log = LoggerFactory.getLogger(DemoShowScheduler.class);
    private static final List<LocalTime> SLOTS = List.of(LocalTime.of(10, 0), LocalTime.of(14, 0), LocalTime.of(19, 0));
    private static final int DAYS_AHEAD = 7;

    private final ScreenRepository screens;
    private final ContentRepository contents;
    private final ShowRepository shows;
    private final Clock clock;
    private final ZoneId zone;

    public DemoShowScheduler(ScreenRepository screens, ContentRepository contents, ShowRepository shows,
                             Clock clock, @Value("${showtime.default-zone}") String zone) {
        this.screens = screens;
        this.contents = contents;
        this.shows = shows;
        this.clock = clock;
        this.zone = ZoneId.of(zone);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional // called through the proxy, so the inner topUp() runs in this transaction
    public void onStartup() {
        topUp();
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${showtime.default-zone}")
    @Transactional
    public void topUp() {
        List<Content> catalogue = contents.findAll(Sort.by("id"));
        if (catalogue.isEmpty()) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        int created = 0;

        for (Screen screen : screens.findAll(Sort.by("id"))) {
            Map<SeatCategory, BigDecimal> prices = defaultPrices(screen);
            for (int day = 0; day <= DAYS_AHEAD; day++) {
                for (int slot = 0; slot < SLOTS.size(); slot++) {
                    OffsetDateTime start = today.plusDays(day).atTime(SLOTS.get(slot)).atZone(zone).toOffsetDateTime();
                    if (!start.isAfter(now.plusHours(1))) {
                        continue;
                    }
                    Content content = catalogue.get((day + slot) % catalogue.size());
                    OffsetDateTime end = start.plusMinutes(content.getDurationMinutes());
                    boolean busy = shows.findScheduledOnScreenBetween(screen.getId(),
                                    start.minus(Show.TURNAROUND), end.plus(Show.TURNAROUND))
                            .stream().anyMatch(s -> s.overlaps(start, end));
                    if (!busy) {
                        shows.save(new Show(content, screen, start, prices));
                        created++;
                    }
                }
            }
        }
        if (created > 0) {
            log.info("Demo mode: scheduled {} new shows for the next {} days", created, DAYS_AHEAD);
        }
    }

    private static Map<SeatCategory, BigDecimal> defaultPrices(Screen screen) {
        Map<SeatCategory, BigDecimal> prices = new EnumMap<>(SeatCategory.class);
        for (SeatCategory category : screen.seatCategories()) {
            prices.put(category, switch (category) {
                case REGULAR -> new BigDecimal("250");
                case PREMIUM -> new BigDecimal("400");
                case RECLINER -> new BigDecimal("750");
            });
        }
        return prices;
    }
}
