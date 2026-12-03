# Hotel Booking System — Low Level Design

Backend design and implementation for a hotel booking platform built with **Java 21** and **Spring Boot 4.2.0**. Guests can discover and filter available properties, create bookings, pay via pluggable payment methods, and cancel with policy-based refunds; property owners (individual or multi-property chains) can onboard properties and room inventory.

## Documentation & Artifacts
- **Requirements:** [docs/requirements.md](docs/requirements.md)
- **Database Schema & Indexes:** [docs/schema.md](docs/schema.md)
- **OpenAPI 3.0 Spec:** [docs/openapi.yaml](docs/openapi.yaml)
- **Search & Filtering LLD:** [docs/search-lld.md](docs/search-lld.md)
- **Cancellation & Policy LLD:** [docs/cancellation-lld.md](docs/cancellation-lld.md)
- **Payment & Gateway LLD:** [docs/payment-lld.md](docs/payment-lld.md)
- **Security Audit Notes:** [docs/security-audit.md](docs/security-audit.md)
- **Test & Coverage Report:** [docs/coverage-report.md](docs/coverage-report.md)

## How to Build & Run

### Prerequisites
- **Java 21** (configured via Gradle toolchain in `build.gradle`; auto-provisioned via Foojay toolchain resolver in `settings.gradle` if not installed locally)
- No separate Gradle installation required — use the included Gradle wrapper (`./gradlew`)

### Commands
```bash
# Compile and build the project
./gradlew build

# Run the Spring Boot application (starts on http://localhost:8080, H2 console at /h2-console)
./gradlew bootRun

# Run unit & integration tests (also updates JaCoCo report)
./gradlew test

# Run tests and PITest mutation analysis (updates docs/reports/jacoco and docs/reports/pitest)
./gradlew test pitest
```

## REST API Overview
Full request/response schemas and examples are in [docs/openapi.yaml](docs/openapi.yaml).

| Method & Path | Purpose |
| :--- | :--- |
| `POST /api/users` | Register a booker user |
| `POST /api/owners` | Register an individual or multi-property chain owner |
| `POST /api/owners/{ownerId}/properties` | Onboard a property with address, amenities, and room types |
| `GET /api/search` | Search available properties (`q`, `from`, `to`, `guests`, optional `minPrice`, `maxPrice`, `starRating`, `amenities`) |
| `POST /api/bookings` | Create a booking (`PENDING_PAYMENT`) and hold per-night room inventory |
| `GET /api/bookings/{bookingId}` | Retrieve booking details and lifecycle status |
| `POST /api/bookings/{bookingId}/payments` | Pay via `CARD`, `UPI`, or `WALLET` (`idempotencyKey` supported) and confirm/fail booking |
| `POST /api/bookings/{bookingId}/cancel` | Cancel booking, apply pluggable refund policy, and release inventory |

## Key Design Decisions
- **Unified Owner Model (`1:N`)**: A standalone single property is represented naturally as an `Owner` with one `Property`, avoiding a separate code path from multi-property chains.
- **Separated Users, Owners, and Booking Guests**: `users` represents registered bookers (required on booking creation), `owners` represents individual or chain property owners, and `booking_guests` captures `1..N` staying guests per booking so bookers can book on behalf of others while preserving a historical guest snapshot.
- **Extensible Property Search**: Search filters (price range, star rating, amenities) are designed around composable filter/specification rules so new filters can be added without modifying the core search pipeline.
- **Double-Booking Prevention via Per-Night Inventory**: `room_inventory` tracks `booked_rooms` per `(room_type_id, stay_date)` with a unique constraint and optimistic locking (`version`). Booking holds rooms atomically across `[check_in, check_out)`, and payment failure or cancellation decrements `booked_rooms` to make inventory immediately discoverable again.
- **Explicit Booking Lifecycle**: Bookings follow clear state transitions (`PENDING_PAYMENT` → `CONFIRMED` / `PAYMENT_FAILED` → `CANCELLED`), driven by payment outcomes and cancellation requests.
- **Pluggable Payment & Cancellation Strategies**: Payment methods (`CARD`, `UPI`, `WALLET`) sit behind a common payment processor abstraction with idempotency keys (`idempotency_key`) and a mocked gateway; refund calculation sits behind a pluggable cancellation policy interface.
- **Decoupled Persistence**: Repository interfaces isolate domain/service logic from the underlying H2 in-memory database so a production RDBMS can be swapped in later.

## Assumptions
- **Half-Open Stay Intervals (`[checkIn, checkOut)`)**: Inventory is held for each night starting at `checkIn` up to `checkOut - 1 day`, so a guest checking out on a date frees the room for a guest checking in on that same date.
- **Uniform Pricing**: Each room type has a flat `basePricePerNight` (`totalAmount = basePricePerNight × nights × roomsBooked`), without dynamic/seasonal rates, multi-currency conversion, or taxes.
- **Single Room Type per Booking**: One booking targets a single `roomTypeId` with `roomsRequested >= 1`.
- **Registered Users & Multi-Guest Snapshots**: A valid registered `user` (`POST /api/users`) is required to create a booking (full authentication/JWT is out of scope), and at least one staying guest must be provided on booking creation (`email`/`phone` are optional at the DB level for co-guests; guest count for capacity checks is derived from the `guests` list).
- **Mocked External Services**: Payment gateway interactions are mocked in-process behind an abstraction rather than calling live third-party APIs.

## What I Would Do With More Time
- **Elasticsearch-Backed Property Discovery (HLD)**: Offload fuzzy text/geo search, multi-attribute filtering, and faceted ranking to Elasticsearch (kept in sync via domain events/CDC) while keeping SQL (`room_inventory`) as the atomic source of truth for booking availability.
- **Pending Hold Expiry & Redis Distributed Locking (HLD)**: Add a scheduled SQL sweeper (using `idx_bookings_status_created`) to automatically expire unpaid `PENDING_PAYMENT` bookings after a configurable TTL (e.g., 15 minutes) and release their held inventory; at an HLD/multi-node scale, explore **Redis with TTL-based holds and distributed locking** specifically for active pending bookings under high contention, paired with SQL reconciliation as the durable source of truth.
- **Dynamic & Seasonal Pricing**: Support date-range rate overrides, weekend multipliers, and promo/coupon engines.
- **Production Database & Concurrency Hardening**: Add Flyway/Liquibase migrations, PostgreSQL support, and pessimistic row locking (`SELECT ... FOR UPDATE`) where strict DB serialization is preferred.
- **Authentication & Authorization**: Add Spring Security + JWT to separate guest endpoints from owner onboarding/management endpoints.
- **Live Swagger UI & Observability**: Wire `springdoc-openapi-starter-webmvc-ui` to serve `/swagger-ui.html` directly from [docs/openapi.yaml](docs/openapi.yaml), plus structured logging and metrics.