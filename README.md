# ShowTime

A movie, concert and event ticketing platform (BookMyShow-style) built as Spring Boot microservices with an Angular frontend.
Designed so that **no seat is ever sold twice**, even when many people book the same seats at the same moment.

> **New machine?** Follow [SETUP.md](SETUP.md): from installing the tools to booking your first ticket.

## What it does

- Browse shows by city and date; pick seats on a **live seat map** (seats others are holding turn grey instantly)
- Log in with **Keycloak** (sign-up, Google-style login page, roles CUSTOMER / PARTNER / ADMIN)
- Seats are **held for 10 minutes** while you pay; abandoned checkouts release them automatically
- **MockPay** checkout (Pay / Simulate failure) drives a real payment lifecycle without real money
- Confirmed bookings get a **signed QR ticket** and a confirmation **email** (open http://localhost:8025)
- **Cancel** a booking up to 2 hours before the show: seats are freed and the payment is refunded
- Venue staff can **verify tickets** at the gate (`GET /api/bookings/tickets/verify?code=...`)
- **Partner hub** (`/partner`, for `partner1` / `admin1`): shows & sales with live occupancy, schedule shows, add movies/events,
  venues and screens (seat-row builder), verify tickets at the gate, and (admins) cities. **Cancelling a show automatically
  cancels and refunds every booking for it** and emails the customers (catalog → `show.cancelled` → booking saga → payment).
- Dark cinema-style UI, with a matching **custom Keycloak theme** for the login and sign-up pages (`deploy/keycloak/themes/showtime`)

## Architecture

```
                    Angular app (4200) ──── Keycloak (8180) login
                         │  REST + JWT            
                         ▼                        ▲ live seats (WebSocket)
                    Gateway (8080)                │
       ┌─────────────┬───┴─────────┬──────────────┤
       ▼             ▼             ▼              │
   catalog (8081)  booking (8083) payment (8084)  inventory (8082)
   shows, venues   saga, tickets  MockPay,        Redis Lua seat holds,
   seat layouts    expiry job     refunds         booked seats (PK guard)
       │             │   ▲  REST     │  ▲            │
       │             │   └───────────┼──┼────────────┘
       ▼             ▼               ▼  │
   PostgreSQL (schema per service)   Kafka: payment.events / booking.events
                                         │
                                         ▼
                                  notification (8085) ──► Mailpit (8025)
```

**Show cancellation:** catalog-service writes `show.cancelled` to its outbox → booking-service cancels every confirmed
booking (refund requested + cancellation email) and fails unpaid ones (holds released) → payment-service refunds.

**Booking flow (saga):**
1. `POST /api/bookings`: booking-service prices the seats (catalog), **holds** them in inventory (Redis Lua, all-or-nothing, 10 min TTL), opens a **payment intent** (payment-service, idempotent on booking id) and stores the booking as `PENDING_PAYMENT`.
2. User pays on MockPay, and payment-service writes `payment.succeeded` to its **outbox** in the same transaction.
3. The outbox relay publishes it to Kafka. booking-service consumes it **idempotently**, confirms the seats in inventory (Postgres primary key = final guard), issues a signed ticket and publishes `booking.confirmed`.
4. notification-service emails the ticket.
5. Compensation: payment failed → `FAILED` + seats released. Window closed → `EXPIRED` + seats released + intent cancelled. Paid but seats lost / booking expired, or user cancels → `refund.requested` → payment-service refunds.

## Tech stack

| Layer | Tech |
| --- | --- |
| Backend | Java 25, Spring Boot 4.1, Spring Cloud Gateway (WebMVC), Spring Security OAuth2 resource server, Spring Data JPA, JdbcTemplate, Flyway |
| Messaging | Apache Kafka 4 (KRaft), transactional outbox, idempotent consumers |
| Data | PostgreSQL 18 (one schema per service), Redis 8 (Lua scripts, TTL) |
| Realtime | Spring WebSocket (live seat map) |
| Auth | Keycloak 26 (OIDC, Authorization Code + PKCE) |
| Frontend | Angular 22 (signals, zoneless, `httpResource`), Angular Material, keycloak-js |
| Ops | Docker Compose (one command), multi-stage Dockerfiles, nginx, GitHub Actions CI |

## Run it

```bash
docker compose up -d --build
```

First build takes 5–10 minutes (downloads dependencies). Then open:

| What | URL |
| --- | --- |
| **App** | http://localhost:4200 |
| Emails sent by the app (Mailpit) | http://localhost:8025 |
| Keycloak admin | http://localhost:8180 (admin / admin) |
| Kafka UI (see the events flow) | http://localhost:8090 |
| Swagger: catalog / booking / payment / inventory | http://localhost:8081/api/catalog/swagger-ui.html · :8083/api/bookings/swagger-ui.html · :8084/api/payments/swagger-ui.html · :8082/api/inventory/swagger-ui.html |

### Test users

| Username | Password | Role |
| --- | --- | --- |
| customer1 | customer1 | CUSTOMER |
| partner1 | partner1 | PARTNER (owns the demo venues, can verify tickets) |
| admin1 | admin1 | ADMIN |

Anyone can also sign up from the app; new users are customers.

## Project structure

```
showtime/
├─ docker-compose.yml     everything: infra + services + frontend
├─ Dockerfile             one multi-stage build for every Spring Boot service
├─ libs/
│  ├─ common-events/      event records shared by producers and consumers
│  ├─ common-web/         ProblemDetail errors, Keycloak role mapping
│  └─ common-messaging/   outbox writer + relay, idempotent-consumer table, event JSON codec
├─ services/
│  ├─ gateway/            routing + CORS
│  ├─ catalog-service/    cities, venues, screens, seat layouts, movies/events, shows (+ demo show scheduler)
│  ├─ inventory-service/  seat holds (Redis Lua), booked seats, live WebSocket updates
│  ├─ booking-service/    bookings, saga, expiry job, cancellation, signed QR tickets
│  ├─ payment-service/    payment intents (MockPay), refunds
│  └─ notification-service/  Kafka → email
├─ frontend/customer-app/ Angular app
├─ deploy/                Postgres init script, Keycloak realm (roles, users, client)
├─ docs/adr/              architecture decision records
└─ http/                  ready-made API requests
```

Each service follows the same layers: `api` (controllers, DTOs) → `service` (rules, orchestration) → `domain` (entities with their state machines) → `repository`, plus `client` (calls to other services), `events` (Kafka listeners) and `config`.

## Design decisions (interview notes)

See [docs/adr](docs/adr). The most important ones:
- [0005 Seat holds: Redis Lua + Postgres primary key](docs/adr/0005-seat-holds-redis-lua.md)
- [0006 Saga + transactional outbox + idempotent consumers](docs/adr/0006-saga-outbox.md)
- [0004 Rejecting overlapping shows](docs/adr/0004-catalog-show-overlap.md)

## Tests

```bash
mvn test                                              # backend unit tests
cd frontend/customer-app && npx ng test --watch=false  # frontend
```

## Roadmap

- [x] v1: catalog, live seat map, seat holds, booking saga, MockPay, refunds, QR tickets, emails, Keycloak, Docker
- [ ] v2: fair flash-sale waiting room, group booking with split payment, partner/admin portal
- [ ] v3: OpenSearch, k6 load tests with published numbers, Kubernetes + Helm, OpenTelemetry, public demo deployment
