package com.showtime.inventory.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record HoldRequest(@NotNull Long showId,
                              @NotEmpty @Size(max = 10) List<@NotNull Long> seatIds,
                              @NotBlank String holder,
                              @Min(30) @Max(1800) int ttlSeconds) {
    }

    public record HoldResponse(Instant heldUntil) {
    }

    public record ReleaseRequest(@NotNull Long showId, @NotEmpty List<@NotNull Long> seatIds, @NotBlank String holder) {
    }

    public record ConfirmRequest(@NotNull Long showId, @NotEmpty List<@NotNull Long> seatIds, @NotNull UUID bookingId) {
    }
}
