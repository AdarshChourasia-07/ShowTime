package com.showtime.booking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Ticket codes are shown as QR codes: "ST1.<bookingId>.<signature>".
 * The signature is an HMAC of the booking id with a server secret, so a code can't be forged
 * or edited to point at another booking. The gate scanner verifies it without trusting the client.
 */
@Component
public class TicketCodes {

    private static final String PREFIX = "ST1";

    private final byte[] secret;

    public TicketCodes(@Value("${showtime.ticket-secret}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issue(UUID bookingId) {
        return PREFIX + "." + bookingId + "." + sign(bookingId.toString());
    }

    /** Returns the booking id if the code is genuine. */
    public Optional<UUID> verify(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String[] parts = code.trim().split("\\.");
        if (parts.length != 3 || !PREFIX.equals(parts[0])) {
            return Optional.empty();
        }
        String expected = sign(parts[1]);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(parts[1]));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest).substring(0, 22);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
