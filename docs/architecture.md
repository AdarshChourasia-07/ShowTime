# ShowTime — Architecture

ShowTime is a BookMyShow-style ticketing platform: customers browse movies and events in their city, pick seats on a
live seat map, pay, and get a QR ticket. Venue partners schedule shows and track sales; admins manage cities.

## Services

| Service | Port | Owns | Talks to |
|---|---|---|---|
| gateway | 8080 | routing, CORS | all services (HTTP) |
| catalog-service | 8081 | cities, venues, screens + seat layouts, movies/events, shows | publishes `show.events` |
| inventory-service | 8082 | seat holds (Redis), booked seats (Postgres), live seat map (WebSocket) | catalog (HTTP) |
| booking-service | 8083 | bookings, saga orchestration, QR tickets | inventory, payment (HTTP); consumes `payment.events`, `show.events`; publishes `booking.events` |
| payment-service | 8084 | payment intents, MockPay, refunds | publishes `payment.events`; consumes `booking.events` (refunds) |
| notification-service | – | emails (Mailpit) | consumes `booking.events` |

Infrastructure: PostgreSQL 18 (one schema per service), Redis 8, Kafka 4 (KRaft), Keycloak 26 (OIDC), Mailpit.

```
 Angular app ──► Gateway ──► catalog / inventory / booking / payment
      │                          │            │          │
      └── Keycloak (login, JWT)  └── Postgres  └── Redis  └── Kafka ──► notification
```

## Key flows

**Booking (saga, orchestrated by booking-service)**
1. Customer selects seats → inventory holds them in Redis atomically (Lua, 10-minute TTL).
2. booking-service creates a payment intent and saves the booking as `PENDING_PAYMENT`.
3. `payment.succeeded` → seats confirmed in Postgres → booking `CONFIRMED` → `booking.confirmed` → ticket email.
4. `payment.failed` / payment window expired → booking `FAILED` / `EXPIRED` → holds released.
5. Paid but seats lost or booking expired → `refund.requested` (compensation).

**Show cancellation**
catalog writes `show.cancelled` to its outbox → booking-service cancels confirmed bookings (refund requested +
cancellation email) and fails unpaid ones (holds released) → payment-service refunds.

## Reliability

- **Transactional outbox:** events are saved in the same DB transaction as the state change, then relayed to Kafka.
- **Idempotent consumers:** each service records processed event ids, so redelivered messages are ignored.
- **No double-selling:** atomic Redis holds + a primary key on `(show_id, seat_id)` for booked seats.
- **Optimistic locking** on bookings and payments.

## Security

Keycloak issues JWTs (Authorization Code + PKCE). Every service validates the token itself and checks roles
(`CUSTOMER`, `PARTNER`, `ADMIN`). Partners can only manage their own venues. Tickets carry an HMAC-signed code.

## Roadmap

- v2: flash-sale virtual queue, group bookings with split payment
- v3: load tests, Kubernetes deployment, observability (metrics, tracing)

Decisions and trade-offs are recorded in [`adr/`](adr/).