package com.showtime.booking.api;

import com.showtime.booking.domain.Booking;
import com.showtime.booking.domain.BookingStatus;
import com.showtime.booking.domain.RefundStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class BookingDtos {

    private BookingDtos() {
    }

    public record CreateBookingRequest(@NotNull Long showId, @NotEmpty @Size(max = 10) List<@NotNull Long> seatIds) {
    }

    public record SeatLine(long seatId, String label, String category, BigDecimal price) {
    }

    public record BookingResponse(UUID id, BookingStatus status, RefundStatus refundStatus,
                                  long showId, String showTitle, String venueName, String screenName,
                                  OffsetDateTime startsAt, List<SeatLine> seats, BigDecimal total,
                                  UUID paymentId, OffsetDateTime expiresAt, String ticketCode,
                                  OffsetDateTime createdAt) {

        public static BookingResponse of(Booking b) {
            return new BookingResponse(b.getId(), b.getStatus(), b.getRefundStatus(),
                    b.getShowId(), b.getShowTitle(), b.getVenueName(), b.getScreenName(), b.getStartsAt(),
                    b.getSeats().stream()
                            .map(s -> new SeatLine(s.getSeatId(), s.getLabel(), s.getCategory(), s.getPrice()))
                            .toList(),
                    b.getTotal(), b.getPaymentId(), b.getExpiresAt(),
                    b.getStatus() == BookingStatus.CONFIRMED ? b.getTicketCode() : null,
                    b.getCreatedAt());
        }
    }

    public record TicketCheck(boolean valid, String message, UUID bookingId, String showTitle,
                              OffsetDateTime startsAt, List<String> seats) {

        public static TicketCheck invalid(String message) {
            return new TicketCheck(false, message, null, null, null, List.of());
        }
    }
}
