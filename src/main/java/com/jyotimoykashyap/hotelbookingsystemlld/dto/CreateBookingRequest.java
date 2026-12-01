package com.jyotimoykashyap.hotelbookingsystemlld.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateBookingRequest(
        @NotBlank(message = "propertyId is required")
        String propertyId,
        @NotBlank(message = "roomTypeId is required")
        String roomTypeId,
        @NotNull(message = "checkIn is required")
        LocalDate checkIn,
        @NotNull(message = "checkOut is required")
        LocalDate checkOut,
        @Min(value = 1, message = "guests must be at least 1")
        int guests,
        @Min(value = 1, message = "roomsRequested must be at least 1")
        int roomsRequested,
        @NotNull(message = "guest details are required")
        @Valid
        GuestDetailsDto guest
) {
}
