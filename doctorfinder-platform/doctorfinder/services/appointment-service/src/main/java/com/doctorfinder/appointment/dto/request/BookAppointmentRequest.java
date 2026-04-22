package com.doctorfinder.appointment.dto.request;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalTime;

// BookAppointmentRequest.java
public record BookAppointmentRequest(
    @NotNull Long doctorId,
    Long clinicId,
    @NotNull Long timeSlotId,
    @NotNull LocalDate date,
    @NotNull LocalTime startTime,
    @NotNull LocalTime endTime,
    @NotBlank @Pattern(regexp = "ONLINE|OFFLINE") String consultationType,
    @Size(max = 500) String patientNotes
) {}
