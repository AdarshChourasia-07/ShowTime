package com.showtime.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "payment")
public class Payment {

    public static final String PROVIDER_MOCKPAY = "MOCKPAY";

    @Id
    private UUID id;

    @Column(name = "booking_id", nullable = false, unique = true)
    private UUID bookingId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "provider_ref")
    private String providerRef;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Version
    private long version;

    protected Payment() {
    }

    public Payment(UUID bookingId, String userId, BigDecimal amount, Instant expiresAt, Instant now) {
        this.id = UUID.randomUUID();
        this.bookingId = bookingId;
        this.userId = userId;
        this.amount = amount;
        this.status = PaymentStatus.PENDING;
        this.provider = PROVIDER_MOCKPAY;
        this.expiresAt = expiresAt.atOffset(ZoneOffset.UTC);
        this.createdAt = now.atOffset(ZoneOffset.UTC);
        this.updatedAt = this.createdAt;
    }

    public boolean windowClosed(Instant now) {
        return expiresAt.toInstant().isBefore(now);
    }

    public void succeed(String providerRef, Instant now) {
        require(PaymentStatus.PENDING);
        this.status = PaymentStatus.SUCCEEDED;
        this.providerRef = providerRef;
        touch(now);
    }

    public void fail(String reason, Instant now) {
        require(PaymentStatus.PENDING);
        this.status = PaymentStatus.FAILED;
        this.failureReason = reason;
        touch(now);
    }

    /** No money was taken: the booking expired or was abandoned. */
    public void cancel(Instant now) {
        require(PaymentStatus.PENDING);
        this.status = PaymentStatus.CANCELLED;
        touch(now);
    }

    public void refund(Instant now) {
        require(PaymentStatus.SUCCEEDED);
        this.status = PaymentStatus.REFUNDED;
        touch(now);
    }

    private void require(PaymentStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Payment " + id + " is " + status + ", expected " + expected);
        }
    }

    private void touch(Instant now) {
        this.updatedAt = now.atOffset(ZoneOffset.UTC);
    }

    public UUID getId() { return id; }
    public UUID getBookingId() { return bookingId; }
    public String getUserId() { return userId; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }
    public String getProvider() { return provider; }
    public String getProviderRef() { return providerRef; }
    public String getFailureReason() { return failureReason; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
