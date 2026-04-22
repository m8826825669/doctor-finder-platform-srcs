package com.doctorfinder.appointment.controller;

import com.doctorfinder.appointment.dto.request.BookAppointmentRequest;
import com.doctorfinder.appointment.dto.request.CancelAppointmentRequest;
import com.doctorfinder.appointment.dto.request.CompleteAppointmentRequest;
import com.doctorfinder.appointment.dto.response.AppointmentResponse;
import com.doctorfinder.appointment.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
@Tag(name = "Appointments", description = "Appointment booking and lifecycle management")
public class AppointmentController {

    private final AppointmentService appointmentService;

    @PostMapping
    @Operation(summary = "Book an appointment (PATIENT)")
    public ResponseEntity<ApiResponse<AppointmentResponse>> book(
            @Valid @RequestBody BookAppointmentRequest request,
            @RequestHeader("X-User-Id") Long patientId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Appointment booked",
                        appointmentService.book(request, patientId)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get appointment by ID")
    public ResponseEntity<ApiResponse<AppointmentResponse>> getById(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Appointment found",
                appointmentService.getById(id, userId)));
    }

    @GetMapping("/patient/{patientId}")
    @Operation(summary = "Get patient's appointment history")
    public ResponseEntity<ApiResponse<Page<AppointmentResponse>>> getPatientAppointments(
            @PathVariable Long patientId,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success("Appointments fetched",
                appointmentService.getPatientAppointments(patientId, pageable)));
    }

    @GetMapping("/doctor/{doctorId}")
    @Operation(summary = "Get doctor's appointment schedule")
    public ResponseEntity<ApiResponse<Page<AppointmentResponse>>> getDoctorAppointments(
            @PathVariable Long doctorId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success("Appointments fetched",
                appointmentService.getDoctorAppointments(doctorId, pageable)));
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancel an appointment")
    public ResponseEntity<ApiResponse<AppointmentResponse>> cancel(
            @PathVariable Long id,
            @Valid @RequestBody CancelAppointmentRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Appointment cancelled",
                appointmentService.cancel(id, request, userId)));
    }

    @PatchMapping("/{id}/complete")
    @Operation(summary = "Mark appointment as completed (DOCTOR)")
    public ResponseEntity<ApiResponse<AppointmentResponse>> complete(
            @PathVariable Long id,
            @Valid @RequestBody CompleteAppointmentRequest request,
            @RequestHeader("X-User-Id") Long doctorUserId) {
        return ResponseEntity.ok(ApiResponse.success("Appointment completed",
                appointmentService.complete(id, doctorUserId, request.doctorNotes())));
    }
}
