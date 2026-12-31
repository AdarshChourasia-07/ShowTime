package com.showtime.inventory.api;

import com.showtime.inventory.api.InventoryDtos.ConfirmRequest;
import com.showtime.inventory.api.InventoryDtos.HoldRequest;
import com.showtime.inventory.api.InventoryDtos.HoldResponse;
import com.showtime.inventory.api.InventoryDtos.ReleaseRequest;
import com.showtime.inventory.service.SeatConflictException;
import com.showtime.inventory.service.SeatInventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.UUID;

/** Service-to-service API used by booking-service. Not exposed through the gateway. */
@RestController
@RequestMapping("/internal/inventory")
public class InternalInventoryController {

    private final SeatInventoryService inventory;

    public InternalInventoryController(SeatInventoryService inventory) {
        this.inventory = inventory;
    }

    @PostMapping("/holds")
    public HoldResponse hold(@Valid @RequestBody HoldRequest r) {
        return new HoldResponse(inventory.hold(r.showId(), r.seatIds(), r.holder(), Duration.ofSeconds(r.ttlSeconds())));
    }

    @PostMapping("/holds/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@Valid @RequestBody ReleaseRequest r) {
        inventory.release(r.showId(), r.seatIds(), r.holder());
    }

    @PostMapping("/bookings/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@Valid @RequestBody ConfirmRequest r) {
        inventory.confirm(r.showId(), r.seatIds(), r.bookingId());
    }

    @PostMapping("/bookings/{bookingId}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseBooking(@PathVariable UUID bookingId) {
        inventory.releaseBooking(bookingId);
    }

    /** 409 with the conflicting seat id, so booking-service can tell the user which seat was lost. */
    @ExceptionHandler(SeatConflictException.class)
    public ProblemDetail seatConflict(SeatConflictException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        problem.setProperty("seatId", e.seatId());
        return problem;
    }
}
