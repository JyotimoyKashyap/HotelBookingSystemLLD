package com.jyotimoykashyap.hotelbookingsystemlld.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record GuestDetailsDto(
        @NotBlank(message = "Guest name is required")
        String name,
        @NotBlank(message = "Guest email is required")
        @Email(message = "Guest email must be valid")
        String email,
        @NotBlank(message = "Guest phone is required")
        String phone
) {
}
