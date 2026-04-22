package com.doctorfinder.appointment.dto.response;
import java.time.*;
public record AppointmentResponse(
    Long id, Long patientId, Long doctorId, Long clinicId, Long timeSlotId,
    LocalDate appointmentDate, LocalTime startTime, LocalTime endTime,
    String status, String consultationType,
    String patientNotes, String doctorNotes, String cancellationReason,
    LocalDateTime createdAt
) {}
