# ADR 0006: Booking/payment saga with a transactional outbox and idempotent consumers

**Status:** accepted · **Date:** 2026-12-28

## Context
A booking touches three services (inventory, booking, payment), each with its own database.
A single distributed transaction (2PC) isn't available or desirable.

## Decision
- **Saga, orchestrated by booking-service.** Create: hold seats → open payment intent → save PENDING_PAYMENT.
  Then events drive it: `payment.succeeded` → confirm seats → CONFIRMED; `payment.failed` → FAILED + release;
  payment window closed → EXPIRED + release; paid but seats lost or booking expired → `refund.requested` (compensation).
- **Transactional outbox.** Services never send to Kafka inside business code. They insert the event into their own
  `outbox` table in the same database transaction as the state change; a relay publishes it
  (`SELECT ... FOR UPDATE SKIP LOCKED`). No "saved but not published" or "published but rolled back".
- **Idempotent consumers.** Kafka delivers at least once. Each consumer records the event id in `processed_event`
  in the same transaction as its change and skips duplicates.
- **Optimistic locking** (`@Version`) on bookings: if the expiry job and a payment event race, one retries with fresh state.

## Consequences
- The system is eventually consistent: after paying, the booking becomes CONFIRMED a moment later (the UI polls).
- Every step is retry-safe, which is what makes the saga reliable.
