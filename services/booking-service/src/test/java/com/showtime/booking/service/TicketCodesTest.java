package com.showtime.booking.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TicketCodesTest {

    private final TicketCodes codes = new TicketCodes("test-secret");

    @Test
    void genuineCodeVerifies() {
        UUID id = UUID.randomUUID();
        assertThat(codes.verify(codes.issue(id))).contains(id);
    }

    @Test
    void editedBookingIdIsRejected() {
        String code = codes.issue(UUID.randomUUID());
        String[] parts = code.split("\\.");
        String forged = parts[0] + "." + UUID.randomUUID() + "." + parts[2];
        assertThat(codes.verify(forged)).isEmpty();
    }

    @Test
    void codeSignedWithAnotherSecretIsRejected() {
        String code = new TicketCodes("other-secret").issue(UUID.randomUUID());
        assertThat(codes.verify(code)).isEmpty();
    }

    @Test
    void garbageIsRejected() {
        assertThat(codes.verify("hello")).isEmpty();
        assertThat(codes.verify(null)).isEmpty();
    }
}
