package com.showtime.payment.service;

import com.showtime.common.events.EventTypes;
import com.showtime.common.events.PaymentEvents.PaymentFailed;
import com.showtime.common.events.PaymentEvents.PaymentRefunded;
import com.showtime.common.events.PaymentEvents.PaymentSucceeded;
import com.showtime.common.events.Topics;
import com.showtime.common.messaging.OutboxWriter;
import com.showtime.common.web.ConflictException;
import com.showtime.common.web.NotFoundException;
import com.showtime.payment.api.PaymentDtos.CreatePaymentRequest;
import com.showtime.payment.api.PaymentDtos.MockOutcome;
import com.showtime.payment.api.PaymentDtos.PaymentResponse;
import com.showtime.payment.domain.Payment;
import com.showtime.payment.domain.PaymentStatus;
import com.showtime.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final OutboxWriter outbox;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, OutboxWriter outbox,
                          PlatformTransactionManager transactionManager, Clock clock) {
        this.payments = payments;
        this.outbox = outbox;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /**
     * Idempotent: the booking id is the idempotency key (UNIQUE in the database). If booking-service
     * retries after a timeout, it gets the same payment back instead of a second charge.
     */
    public PaymentResponse create(CreatePaymentRequest r) {
        return payments.findByBookingId(r.bookingId())
                .map(PaymentResponse::of)
                .orElseGet(() -> {
                    try {
                        return tx.execute(s -> PaymentResponse.of(payments.save(
                                new Payment(r.bookingId(), r.userId(), r.amount(), r.expiresAt(), clock.instant()))));
                    } catch (DataIntegrityViolationException raced) {
                        // Two requests for the same booking at the same moment: the other one won.
                        return payments.findByBookingId(r.bookingId()).map(PaymentResponse::of).orElseThrow();
                    }
                });
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(UUID id, String userId, boolean admin) {
        Payment payment = find(id);
        if (!admin && !payment.getUserId().equals(userId)) {
            throw new AccessDeniedException("Not your payment");
        }
        return PaymentResponse.of(payment);
    }

    /**
     * MockPay checkout: the user clicks "Pay" or "Simulate failure". In production this is where the
     * gateway's signed webhook lands. The result is published as an event through the outbox.
     */
    @Transactional
    public PaymentResponse mockPay(UUID id, MockOutcome outcome, String userId) {
        Payment payment = find(id);
        if (!payment.getUserId().equals(userId)) {
            throw new AccessDeniedException("Not your payment");
        }
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("This payment is already " + payment.getStatus());
        }
        Instant now = clock.instant();
        if (payment.windowClosed(now)) {
            // booking-service's expiry job releases the seats and its booking.expired event cancels this intent
            throw new ConflictException("The payment window has closed and the seats were released. Please book again.");
        }

        if (outcome == MockOutcome.SUCCESS) {
            payment.succeed("mockpay_" + UUID.randomUUID().toString().substring(0, 12), now);
            outbox.write(Topics.PAYMENT_EVENTS, EventTypes.PAYMENT_SUCCEEDED, payment.getBookingId().toString(),
                    new PaymentSucceeded(payment.getId(), payment.getBookingId(), payment.getAmount()));
        } else {
            payment.fail("Card declined (simulated)", now);
            outbox.write(Topics.PAYMENT_EVENTS, EventTypes.PAYMENT_FAILED, payment.getBookingId().toString(),
                    new PaymentFailed(payment.getId(), payment.getBookingId(), payment.getFailureReason()));
        }
        return PaymentResponse.of(payment);
    }

    /** Saga compensation from booking-service. Safe to receive twice. */
    @Transactional
    public void refund(UUID bookingId, String reason) {
        payments.findByBookingId(bookingId).ifPresent(payment -> {
            Instant now = clock.instant();
            switch (payment.getStatus()) {
                case SUCCEEDED -> {
                    payment.refund(now);
                    outbox.write(Topics.PAYMENT_EVENTS, EventTypes.PAYMENT_REFUNDED, bookingId.toString(),
                            new PaymentRefunded(payment.getId(), bookingId, payment.getAmount()));
                    log.info("Refunded {} for booking {} ({})", payment.getAmount(), bookingId, reason);
                }
                case PENDING -> payment.cancel(now); // nothing was charged
                default -> log.debug("Refund for booking {} ignored: payment is {}", bookingId, payment.getStatus());
            }
        });
    }

    /** The booking expired before payment: close the intent so a late "Pay" click is rejected. */
    @Transactional
    public void cancelForExpiredBooking(UUID bookingId) {
        payments.findByBookingId(bookingId)
                .filter(p -> p.getStatus() == PaymentStatus.PENDING)
                .ifPresent(p -> p.cancel(clock.instant()));
    }

    private Payment find(UUID id) {
        return payments.findById(id).orElseThrow(() -> new NotFoundException("Payment", id));
    }
}
