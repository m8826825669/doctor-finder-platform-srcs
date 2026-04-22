package com.doctorfinder.doctor.controller;

import com.doctorfinder.doctor.dto.request.CreateDoctorRequest;
import com.doctorfinder.doctor.dto.request.ScheduleRequest;
import com.doctorfinder.doctor.dto.request.UpdateDoctorRequest;
import com.doctorfinder.doctor.dto.response.*;
import com.doctorfinder.doctor.service.DoctorProfileService;
import com.doctorfinder.doctor.service.SlotManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * DoctorController — REST endpoints for doctor profile management.
 * SOLID (SRP): Pure HTTP handling, all logic delegated to services.
 */
@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
@Tag(name = "Doctors", description = "Doctor profile and availability management")
public class DoctorController {

    private final DoctorProfileService doctorProfileService;
    private final SlotManagementService slotManagementService;

    // ─── Profile Endpoints ────────────────────────────────────────────────────

    @PostMapping
    @Operation(summary = "Create doctor profile (DOCTOR role)")
    public ResponseEntity<ApiResponse<DoctorDetailResponse>> createProfile(
            @Valid @RequestBody CreateDoctorRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Profile created",
                        doctorProfileService.createProfile(request, userId)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update doctor profile")
    public ResponseEntity<ApiResponse<DoctorDetailResponse>> updateProfile(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDoctorRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Profile updated",
                doctorProfileService.updateProfile(id, request, userId)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get doctor by ID (public)")
    public ResponseEntity<ApiResponse<DoctorDetailResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Doctor found",
                doctorProfileService.getById(id)));
    }

    @GetMapping("/me")
    @Operation(summary = "Get own doctor profile")
    public ResponseEntity<ApiResponse<DoctorDetailResponse>> getMyProfile(
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Profile fetched",
                doctorProfileService.getByUserId(userId)));
    }

    @GetMapping
    @Operation(summary = "List all active doctors (paginated)")
    public ResponseEntity<ApiResponse<Page<DoctorSummaryResponse>>> listAll(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success("Doctors fetched",
                doctorProfileService.listAll(pageable)));
    }

    // ─── Admin Actions ────────────────────────────────────────────────────────

    @PatchMapping("/{id}/approve")
    @Operation(summary = "Approve doctor profile (ADMIN only)")
    public ResponseEntity<ApiResponse<Void>> approve(
            @PathVariable Long id,
            @RequestHeader("X-User-Role") String role) {
        requireAdmin(role);
        doctorProfileService.approveDoctor(id);
        return ResponseEntity.ok(ApiResponse.success("Doctor approved", null));
    }

    @PatchMapping("/{id}/suspend")
    @Operation(summary = "Suspend doctor (ADMIN only)")
    public ResponseEntity<ApiResponse<Void>> suspend(
            @PathVariable Long id,
            @RequestHeader("X-User-Role") String role) {
        requireAdmin(role);
        doctorProfileService.suspendDoctor(id);
        return ResponseEntity.ok(ApiResponse.success("Doctor suspended", null));
    }

    // ─── Schedule & Slot Endpoints ────────────────────────────────────────────

    @PostMapping("/{id}/schedule")
    @Operation(summary = "Set weekly schedule (DOCTOR role)")
    public ResponseEntity<ApiResponse<ScheduleResponse>> setSchedule(
            @PathVariable Long id,
            @Valid @RequestBody ScheduleRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Schedule created",
                        slotManagementService.createSchedule(id, request)));
    }

    @GetMapping("/{id}/slots")
    @Operation(summary = "Get available slots for a doctor on a date")
    public ResponseEntity<ApiResponse<List<TimeSlotResponse>>> getSlots(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success("Slots fetched",
                slotManagementService.getAvailableSlots(id, date)));
    }

    @PatchMapping("/slots/{slotId}/block")
    @Operation(summary = "Block a slot (DOCTOR role — time off)")
    public ResponseEntity<ApiResponse<Void>> blockSlot(
            @PathVariable Long slotId,
            @RequestHeader("X-User-Id") Long userId) {
        slotManagementService.blockSlot(slotId, userId);
        return ResponseEntity.ok(ApiResponse.success("Slot blocked", null));
    }

    // Internal endpoint — called by appointment-service
    @PatchMapping("/slots/{slotId}/lock")
    @Operation(summary = "Internal: lock slot for booking")
    public ResponseEntity<Boolean> lockSlot(
            @PathVariable Long slotId,
            @RequestParam Long appointmentId) {
        return ResponseEntity.ok(slotManagementService.lockSlot(slotId, appointmentId));
    }

    @PatchMapping("/slots/{slotId}/release")
    @Operation(summary = "Internal: release a locked slot")
    public ResponseEntity<Void> releaseSlot(@PathVariable Long slotId) {
        slotManagementService.releaseSlot(slotId);
        return ResponseEntity.ok().build();
    }

    // ─── Helper ───────────────────────────────────────────────────────────────

    private void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw new com.doctorfinder.doctor.exception.UnauthorizedException("Admin access required");
        }
    }
}
