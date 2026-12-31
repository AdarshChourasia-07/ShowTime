# ADR 0005: Seat holds in Redis with Lua scripts, booked seats guarded by a Postgres primary key

**Status:** accepted · **Date:** 2026-12-28

## Context
Many users click the same seats at the same moment, especially for popular shows. Selling a seat twice
is the one failure a ticketing system can't have.

## Decision
- A **hold** is a Redis key `hold:{showId}:{seatId}` whose value is the booking id, with a 10-minute TTL.
- Holding several seats runs as **one Lua script**: check every seat is free, then set them all. Redis runs
  scripts atomically, so two users can never both get the same seat. All-or-nothing: no half-held groups.
- The `{showId}` hash tag keeps a show's keys in one Redis Cluster slot (needed for multi-key scripts).
- When payment succeeds, the seats are inserted into `booked_seat` with primary key `(show_id, seat_id)`.
  That is the final guarantee: even if a hold expired and the seat was re-taken, the database refuses a second booking.

## Consequences
- Holds clean themselves up (TTL); abandoned checkouts free seats automatically.
- Redis is on the booking path; if Redis is down, new bookings fail fast (existing tickets are unaffected).
- Live seat maps are pushed over WebSocket from inventory-service; with several instances, the push would go through Redis pub/sub.
