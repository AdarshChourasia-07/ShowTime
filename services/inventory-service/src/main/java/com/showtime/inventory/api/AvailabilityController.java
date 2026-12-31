package com.showtime.inventory.api;

import com.showtime.inventory.service.SeatInventoryService;
import com.showtime.inventory.service.SeatInventoryService.Availability;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Public: which seats of a show are held or booked right now. Everything else is free. */
@RestController
public class AvailabilityController {

    private final SeatInventoryService inventory;

    public AvailabilityController(SeatInventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/api/inventory/shows/{showId}/seats")
    public Availability seats(@PathVariable long showId) {
        return inventory.availability(showId);
    }
}
