package com.doctorfinder.appointment.dto.request;
import jakarta.validation.constraints.*;
public record CancelAppointmentRequest(
    @Size(max = 500) String reason,
    @NotBlank String cancelledBy
) {}
