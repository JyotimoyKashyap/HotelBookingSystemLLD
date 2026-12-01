# Hotel Booking System - Low Level Design
## Problem Statement
Design and implement the backend for a hotel booking platform. Guests discover properties and book them for a
range of dates; property owners onboard their properties onto the platform. A booking is paid for and can later be
cancelled.
## Functional requirements:
### Property Discovery
• Search and browse properties by criteria such as city or locality, check-in and check-out dates, and
number of guests.
• Support filters such as price range, amenities, and star rating — and design so that new filters can be
added later without reworking the search.
• Return only properties that are actually available for the requested dates.
### Addition of Property
• Onboard a new property with its details: name, location, room types, amenities, and pricing.
• Support both a single standalone property and a multi-property owner — a group or chain that owns and
manages several properties under one account.
• Model a single property as a natural special case of the multi-property structure, rather than a separate
hard-coded path.
### Booking a Property
• Book a specific property and room type for a date range and a given number of guests.
• Check availability and prevent double-booking of the same inventory for overlapping dates.
• Produce a booking with a clear lifecycle and well-defined states.
### Payment
• Take payment for a booking.
• Support multiple payment methods (for example card, UPI, wallet) behind a common abstraction, so new
methods can be plugged in.
• Let the payment outcome drive the booking state — for example, confirm the booking on success.
### Cancellation
• Cancel an existing booking.
• Apply a cancellation and refund policy — this can be simple, but should be pluggable.
• Release the held inventory so it becomes discoverable and bookable again.

## Technical Requirements
• Java 17+ and Spring Boot.
• Expose the core operations — discovery, add, book, pay, cancel. REST endpoints are preferred; a clean
service layer exercised by tests is also acceptable.
• In-memory persistence (collections or H2) is fine — do not spend time on a production database — but
keep it behind repository interfaces so it could be swapped later.
• Mock any third-party dependency (e.g. a payment gateway) behind your own abstraction.
• Include a README covering how to build and run, plus your key assumptions.

## Deliverables
• A runnable Spring Boot project (source and build file).
• A short README: how to run, key design decisions, assumptions, and what you would do with more time.
• Unit tests for the core business logic.
---

## API Design

### 1. Search Properties
```http
GET /api/search?q=Hyderabad&from=2026-12-10&to=2026-12-13&guests=2&minPrice=2000&maxPrice=8000&starRating=4&amenities=WIFI,POOL
```
Searches for available properties matching the search criteria and optional extensible filters:
1. `q` — Location (City or Locality)
2. `from` & `to` — Check-in and check-out dates (`yyyy-MM-dd`)
3. `guests` — Number of guests
4. Optional filters — `minPrice`, `maxPrice`, `starRating`, `amenities` (plus additional filter parameters backed by a pluggable filter chain)

Returns a JSON object (`SearchResponse.java`) containing only properties and room types with available inventory for the requested dates.

#### Response (`200 OK`)
```json
{
  "query": {
    "location": "Hyderabad",
    "from": "2026-12-10",
    "to": "2026-12-13",
    "guests": 2
  },
  "totalResults": 1,
  "properties": [
    {
      "propertyId": "prop_101",
      "name": "Hotel Leela Palace",
      "starRating": 5,
      "address": {
        "street_address": "X Marg, Connaught Place",
        "landmark": "Near Gym",
        "locality": "Banjara Hills",
        "city": "Hyderabad",
        "pincode": "500049"
      },
      "amenities": ["WIFI", "POOL", "PARKING"],
      "availableRoomTypes": [
        {
          "roomTypeId": "rt_deluxe",
          "name": "Deluxe King",
          "maxGuests": 3,
          "availableRooms": 4,
          "pricePerNight": 5500.00,
          "totalPrice": 16500.00
        }
      ]
    }
  ]
}
```

---

### 2. Addition of Property (and Owner Onboarding)
Both single standalone properties and multi-property groups/chains share the same `Owner` model (`1..N` properties per owner).

#### Create Owner
```http
POST /api/owners
```
##### Request
```json
{
  "name": "Leela Hospitality Group",
  "email": "onboarding@leela.example",
  "phone": "+91-9876543210"
}
```
##### Response (`201 Created`)
```json
{
  "ownerId": "own_01",
  "name": "Leela Hospitality Group"
}
```

#### Add Property
```http
POST /api/properties
```
##### Request
```json
{
  "ownerId": "own_01",
  "name": "Hotel Leela Palace",
  "starRating": 5,
  "address": {
    "street_address": "X Marg, Connaught Place",
    "landmark": "Near Gym",
    "locality": "Banjara Hills",
    "city": "Hyderabad",
    "pincode": "500049"
  },
  "amenities": ["WIFI", "POOL", "GYM", "PARKING"],
  "roomTypes": [
    {
      "name": "Deluxe King",
      "maxGuests": 3,
      "totalInventory": 10,
      "basePricePerNight": 5500.00,
      "amenities": ["AC", "TV", "BALCONY"]
    },
    {
      "name": "Executive Suite",
      "maxGuests": 4,
      "totalInventory": 4,
      "basePricePerNight": 9500.00,
      "amenities": ["AC", "TV", "LOUNGE_ACCESS"]
    }
  ]
}
```
##### Response (`201 Created`)
```json
{
  "propertyId": "prop_101",
  "ownerId": "own_01",
  "name": "Hotel Leela Palace",
  "roomTypes": [
    { "roomTypeId": "rt_deluxe", "name": "Deluxe King", "totalInventory": 10 },
    { "roomTypeId": "rt_suite", "name": "Executive Suite", "totalInventory": 4 }
  ]
}
```

---

### 3. Book a Property
Reserves inventory for `[checkIn, checkOut)` and creates a booking in `PENDING_PAYMENT` state. Returns `409 Conflict` if the requested room type does not have sufficient inventory for overlapping dates.

#### Create Booking
```http
POST /api/bookings
```
##### Request
```json
{
  "propertyId": "prop_101",
  "roomTypeId": "rt_deluxe",
  "checkIn": "2026-12-10",
  "checkOut": "2026-12-13",
  "guests": 2,
  "roomsRequested": 1,
  "guest": {
    "name": "Aarav Sharma",
    "email": "aarav@example.com",
    "phone": "+91-9988776655"
  }
}
```
##### Response (`201 Created`)
```json
{
  "bookingId": "bkg_9001",
  "propertyId": "prop_101",
  "roomTypeId": "rt_deluxe",
  "status": "PENDING_PAYMENT",
  "checkIn": "2026-12-10",
  "checkOut": "2026-12-13",
  "guests": 2,
  "roomsBooked": 1,
  "totalAmount": 16500.00,
  "currency": "INR",
  "createdAt": "2026-12-01T18:15:00Z"
}
```

#### Get Booking Status
```http
GET /api/bookings/{bookingId}
```
Returns the current booking details and lifecycle state (`PENDING_PAYMENT`, `CONFIRMED`, `PAYMENT_FAILED`, `CANCELLED`).

---

### 4. Payment
Processes payment using a pluggable payment method strategy (`CARD`, `UPI`, `WALLET`). The payment result drives the booking state transition (`CONFIRMED` on success, `PAYMENT_FAILED` and inventory release on failure).

```http
POST /api/bookings/{bookingId}/payments
```
##### Request
```json
{
  "method": "UPI",
  "idempotencyKey": "pay-req-12345",
  "details": {
    "upiId": "aarav@okaxis"
  }
}
```
> Example `details` for other methods:
> - `CARD`: `{"cardToken": "tok_visa_4242"}`
> - `WALLET`: `{"walletProvider": "PAYTM", "walletAccountId": "w_123"}`

##### Response (`200 OK`)
```json
{
  "paymentId": "pay_5001",
  "bookingId": "bkg_9001",
  "method": "UPI",
  "amount": 16500.00,
  "paymentStatus": "SUCCESS",
  "bookingStatus": "CONFIRMED",
  "gatewayReference": "mock_txn_8821",
  "processedAt": "2026-12-01T18:16:05Z"
}
```

---

### 5. Cancellation
Cancels an existing booking, applies the configured pluggable cancellation/refund policy, transitions the booking to `CANCELLED`, and releases the held inventory so it becomes discoverable and bookable again.

```http
POST /api/bookings/{bookingId}/cancel
```
##### Request
```json
{
  "reason": "Change of travel plans"
}
```
##### Response (`200 OK`)
```json
{
  "bookingId": "bkg_9001",
  "bookingStatus": "CANCELLED",
  "refundAmount": 13200.00,
  "refundPercentage": 80,
  "policyApplied": "20_PERCENT_FEE_WITHIN_7_DAYS",
  "inventoryReleased": true,
  "cancelledAt": "2026-12-01T18:20:00Z"
}
```

---

## Schema Design

The persistence layer uses an **H2 in-memory relational database** behind repository interfaces so it can be swapped for PostgreSQL/MySQL later without changing domain or service logic.

### Entity-Relationship Diagram

```mermaid
erDiagram
    owners ||--o{ properties : owns
    properties ||--o{ property_amenities : has
    properties ||--o{ room_types : offers
    room_types ||--o{ room_type_amenities : has
    room_types ||--o{ room_inventory : tracks
    properties ||--o{ bookings : receives
    room_types ||--o{ bookings : reserves
    bookings ||--o{ payments : settled_by
    bookings ||--o| cancellations : cancelled_via

    owners {
        VARCHAR id PK
        VARCHAR name
        VARCHAR email UK
        VARCHAR phone
        TIMESTAMP created_at
    }

    properties {
        VARCHAR id PK
        VARCHAR owner_id FK
        VARCHAR name
        INT star_rating
        VARCHAR street_address
        VARCHAR landmark
        VARCHAR locality
        VARCHAR city
        VARCHAR pincode
        TIMESTAMP created_at
    }

    property_amenities {
        VARCHAR property_id PK,FK
        VARCHAR amenity PK
    }

    room_types {
        VARCHAR id PK
        VARCHAR property_id FK
        VARCHAR name
        INT max_guests
        INT total_inventory
        DECIMAL base_price_per_night
    }

    room_type_amenities {
        VARCHAR room_type_id PK,FK
        VARCHAR amenity PK
    }

    room_inventory {
        VARCHAR id PK
        VARCHAR room_type_id FK
        DATE stay_date
        INT booked_rooms
        BIGINT version
    }

    bookings {
        VARCHAR id PK
        VARCHAR property_id FK
        VARCHAR room_type_id FK
        DATE check_in
        DATE check_out
        INT guests
        INT rooms_booked
        DECIMAL total_amount
        VARCHAR currency
        VARCHAR status
        VARCHAR guest_name
        VARCHAR guest_email
        VARCHAR guest_phone
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    payments {
        VARCHAR id PK
        VARCHAR booking_id FK
        VARCHAR idempotency_key UK
        VARCHAR method
        DECIMAL amount
        VARCHAR status
        VARCHAR gateway_reference
        TEXT details_json
        TIMESTAMP processed_at
    }

    cancellations {
        VARCHAR id PK
        VARCHAR booking_id FK,UK
        VARCHAR reason
        DECIMAL refund_amount
        INT refund_percentage
        VARCHAR policy_applied
        BOOLEAN inventory_released
        TIMESTAMP cancelled_at
    }
```

### Key Schema Decisions
- **Unified Owner Model (`owners` -> `properties`)**: A standalone property is simply an `owner` with one row in `properties`; hotel chains share the exact same schema with multiple `properties`.
- **Per-Night Inventory (`room_inventory`)**: Tracks `booked_rooms` per `(room_type_id, stay_date)` with a unique constraint and optimistic lock `version` column. Creating a booking holds rooms across `[check_in, check_out)` atomically to prevent double-booking; payment failure or cancellation decrements `booked_rooms` to release inventory immediately.
- **Normalized Amenities (`property_amenities`, `room_type_amenities`)**: Stored as join tables rather than comma-separated strings so amenity filters can query cleanly in SQL/JPA.
- **Idempotent Payments (`payments.idempotency_key`)**: Unique constraint on `idempotency_key` prevents duplicate charges on client retries, while `bookings` can retain multiple payment attempts (e.g., a failed attempt followed by a successful retry).
- **1-to-1 Cancellation Audit (`cancellations.booking_id`)**: Unique foreign key ensures a booking can only be cancelled once while preserving the refund breakdown and applied policy name.

### Indexes & Query Patterns

These indexes will be declared on the JPA entities (via `@Table(indexes = ...)` / `@UniqueConstraint`) so H2 creates them automatically and they carry over directly to production RDBMS engines:

| Table | Index Name | Columns | Type | Query / Access Pattern Served |
| :--- | :--- | :--- | :--- | :--- |
| `owners` | `uk_owners_email` | `(email)` | Unique | Owner lookup and duplicate-onboarding prevention |
| `properties` | `idx_properties_city_rating` | `(city, star_rating)` | Composite | Property search by city with optional star-rating filter |
| `properties` | `idx_properties_locality_rating` | `(locality, star_rating)` | Composite | Property search by locality with optional star-rating filter |
| `properties` | `idx_properties_owner` | `(owner_id)` | B-Tree | Fetching all properties managed by a multi-property owner |
| `property_amenities` | `idx_prop_amenities_amenity` | `(amenity, property_id)` | Composite | Filtering properties that match requested amenities (e.g. `WIFI`, `POOL`) |
| `room_types` | `idx_room_types_prop_guests_price` | `(property_id, max_guests, base_price_per_night)` | Composite | Filtering room types by property, guest capacity (`>= guests`), and price range |
| `room_inventory` | `uk_room_inventory_type_date` | `(room_type_id, stay_date)` | Unique | Per-night availability range scans `[from, to)` and atomic room holds/releases |
| `bookings` | `idx_bookings_room_status_dates` | `(room_type_id, status, check_in, check_out)` | Composite | Checking active bookings for a room type across date windows |
| `bookings` | `idx_bookings_status_created` | `(status, created_at)` | Composite | Sweeping expired `PENDING_PAYMENT` holds to release unclaimed inventory |
| `bookings` | `idx_bookings_guest_email` | `(guest_email)` | B-Tree | Looking up a guest's booking history |
| `payments` | `uk_payments_idempotency` | `(idempotency_key)` | Unique | Idempotent payment processing on client retries |
| `payments` | `idx_payments_booking_time` | `(booking_id, processed_at)` | Composite | Listing payment attempts for a booking in chronological order |
| `cancellations` | `uk_cancellations_booking` | `(booking_id)` | Unique | Enforcing single cancellation per booking and fast audit lookup |


