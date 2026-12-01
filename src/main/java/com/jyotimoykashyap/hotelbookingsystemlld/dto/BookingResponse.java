package com.jyotimoykashyap.hotelbookingsystemlld.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record BookingResponse(
        String bookingId,
        String propertyId,
        String roomTypeId,
        String status,
        LocalDate checkIn,
        LocalDate checkOut,
        int guests,
        int roomsBooked,
        BigDecimal totalAmount,
        String currency,
        Instant createdAt
) {
}
