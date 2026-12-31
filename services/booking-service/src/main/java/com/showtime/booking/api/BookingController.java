package com.showtime.booking.api;

import com.showtime.booking.api.BookingDtos.BookingResponse;
import com.showtime.booking.api.BookingDtos.CreateBookingRequest;
import com.showtime.booking.api.BookingDtos.TicketCheck;
import com.showtime.booking.service.BookingService;
import com.showtime.booking.service.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /** Holds the seats for 10 minutes and returns a booking waiting for payment. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(@Valid @RequestBody CreateBookingRequest request, Authentication auth) {
        return bookingService.create(request, CurrentUser.from(auth));
    }

    @GetMapping("/mine")
    public List<BookingResponse> mine(Authentication auth) {
        return bookingService.mine(CurrentUser.from(auth));
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable UUID id, Authentication auth) {
        return bookingService.get(id, CurrentUser.from(auth));
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable UUID id, Authentication auth) {
        return bookingService.cancel(id, CurrentUser.from(auth));
    }

    /** Gate check for venue staff: GET /api/bookings/tickets/verify?code=ST1.... */
    @GetMapping("/tickets/verify")
    @PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
    public TicketCheck verify(@RequestParam String code) {
        return bookingService.verifyTicket(code);
    }
}
