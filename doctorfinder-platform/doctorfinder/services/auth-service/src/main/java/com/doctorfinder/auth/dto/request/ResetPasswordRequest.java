package com.doctorfinder.auth.dto.request;
import jakarta.validation.constraints.*;
public record ResetPasswordRequest(
    @NotBlank @Email String email,
    @NotBlank @Size(min=6, max=6) String otp,
    @NotBlank @Size(min=8) String newPassword
) {}
