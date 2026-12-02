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



