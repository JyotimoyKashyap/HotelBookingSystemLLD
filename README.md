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
