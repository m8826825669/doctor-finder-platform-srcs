package com.doctorfinder.appointment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Appointment — the core transactional entity.
 * Represents a confirmed booking between a patient and a doctor.
 *
 * Status Lifecycle:
 * BOOKED → CONFIRMED (after payment) → COMPLETED (after consultation)
 *       ↘ CANCELLED (by patient or doctor)
 *       ↘ NO_SHOW (patient didn't attend)
 */
@Entity
@Table(
    name = "appointments",
    schema = "appointment_schema",
    indexes = {
        @Index(name = "idx_appt_patient",     columnList = "patient_id"),
        @Index(name = "idx_appt_doctor",      columnList = "doctor_id"),
        @Index(name = "idx_appt_doctor_date", columnList = "doctor_id, appointment_date"),
        @Index(name = "idx_appt_status",      columnList = "status"),
        @Index(name = "idx_appt_slot",        columnList = "time_slot_id", unique = true)
    }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(name = "clinic_id")
    private Long clinicId;

    /** References doctor_schema.time_slots.id — unique per appointment */
    @Column(name = "time_slot_id", nullable = false, unique = true)
    private Long timeSlotId;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate appointmentDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "consultation_type", nullable = false, length = 20)
    private ConsultationType consultationType;

    @Column(name = "patient_notes", columnDefinition = "TEXT")
    private String patientNotes;      // Patient's symptoms/reason

    @Column(name = "doctor_notes", columnDefinition = "TEXT")
    private String doctorNotes;       // Written after consultation

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancelled_by", length = 20)
    private String cancelledBy;       // "PATIENT" | "DOCTOR" | "ADMIN"

    @Column(name = "reminder_sent")
    @Builder.Default
    private boolean reminderSent = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ─── Enums ────────────────────────────────────────────────────────────────

    public enum AppointmentStatus {
        BOOKED, CONFIRMED, COMPLETED, CANCELLED, NO_SHOW
    }

    public enum ConsultationType {
        ONLINE, OFFLINE
    }

    // ─── Domain Methods ───────────────────────────────────────────────────────

    public boolean isCancellable() {
        return status == AppointmentStatus.BOOKED || status == AppointmentStatus.CONFIRMED;
    }

    public boolean isCompletable() {
        return status == AppointmentStatus.CONFIRMED || status == AppointmentStatus.BOOKED;
    }
}
