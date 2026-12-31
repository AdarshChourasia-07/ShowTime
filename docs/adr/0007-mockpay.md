# ADR 0007: MockPay instead of a real payment gateway in v1

**Status:** accepted · **Date:** 2026-12-28

## Context
The project must run anywhere with one command and no accounts or API keys, including on a free demo host.

## Decision
payment-service implements the real payment lifecycle (intent → succeeded/failed → refunded, idempotency key,
payment window, outbox events) with a built-in "MockPay" provider. The checkout page shows Pay / Simulate failure
buttons, which stand in for the gateway's webhook.

## Consequences
- Swapping in Razorpay or Stripe (test mode) only changes how an intent is created and how the webhook is received;
  the saga and events stay the same.
