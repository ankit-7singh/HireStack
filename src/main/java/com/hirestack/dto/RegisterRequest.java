package com.hirestack.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 120) String name,
        @Email @NotBlank @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 80) String country,
        @NotBlank @Size(max = 8) String countryCode,
        @NotBlank @Pattern(regexp = "[0-9]{7,15}", message = "Phone number must contain 7 to 15 digits") @Size(max = 20) String phoneNumber) {
}
