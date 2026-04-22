// ─── Request DTOs ──────────────────────────────────────────────────────────

// RegisterRequest.java
package com.doctorfinder.auth.dto.request;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record RegisterRequest(
    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
    String name,

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    String email,

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "Invalid Indian phone number")
    String phone,

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$",
        message = "Password must contain uppercase, lowercase, digit and special character"
    )
    String password,

    @NotBlank(message = "Role is required")
    @Pattern(regexp = "^(PATIENT|DOCTOR)$", message = "Role must be PATIENT or DOCTOR")
    String role,

    String gender,

    LocalDate dateOfBirth
) {}
