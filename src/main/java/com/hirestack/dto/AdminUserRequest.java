package com.hirestack.dto;

import jakarta.validation.constraints.*;

public record AdminUserRequest(@NotBlank String name, @Email @NotBlank String email, @Size(min = 8) String password,
        @NotBlank String countryCode, @NotBlank String phoneNumber, @NotBlank String role) {
}
