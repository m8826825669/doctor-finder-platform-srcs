package com.doctorfinder.doctor.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

// ─── Clinic ──────────────────────────────────────────────────────────────────

@Entity
@Table(name = "clinics", schema = "doctor_schema")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class Clinic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String address;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, length = 100)
    private String state;

    @Column(length = 10)
    private String pincode;

    @Column(precision = 9, scale = 6)
    private Double latitude;

    @Column(precision = 9, scale = 6)
    private Double longitude;

    @Column(name = "phone", length = 15)
    private String phone;

    @Column(name = "facilities", columnDefinition = "TEXT")
    private String facilities;   // JSON or comma-separated

    @Column(name = "working_hours", length = 100)
    private String workingHours; // e.g., "Mon-Sat 9AM-8PM"

    @OneToMany(mappedBy = "clinic", cascade = CascadeType.ALL)
    @Builder.Default
    private List<DoctorClinic> doctors = new ArrayList<>();
}

// ─── DoctorClinic (Join Table with extra data) ───────────────────────────────

@Entity
@Table(
    name = "doctor_clinics",
    schema = "doctor_schema",
    uniqueConstraints = @UniqueConstraint(columnNames = {"doctor_id", "clinic_id"})
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class DoctorClinic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "clinic_id", nullable = false)
    private Clinic clinic;

    @Column(name = "is_primary")
    @Builder.Default
    private boolean primary = false;
}

// ─── Schedule ────────────────────────────────────────────────────────────────

/**
 * Schedule — defines a doctor's recurring weekly availability at a clinic.
 * e.g., Doctor A is available at Clinic B every Monday from 10:00 to 14:00 in 15-min slots.
 */
@Entity
@Table(name = "schedules", schema = "doctor_schema")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class Schedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(name = "clinic_id")
    private Long clinicId;

    /** 0=Sunday, 1=Monday, ..., 6=Saturday */
    @Column(name = "day_of_week", nullable = false)
    private Integer dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    /** Duration of each appointment slot in minutes */
    @Column(name = "slot_duration_minutes")
    @Builder.Default
    private Integer slotDurationMinutes = 15;

    @Column(name = "max_patients")
    @Builder.Default
    private Integer maxPatients = 20;

    @Enumerated(EnumType.STRING)
    @Column(name = "consultation_type", length = 20)
    @Builder.Default
    private ConsultationType consultationType = ConsultationType.BOTH;

    @Column(name = "is_active")
    @Builder.Default
    private boolean active = true;

    public enum ConsultationType { ONLINE, OFFLINE, BOTH }
}

// ─── TimeSlot ────────────────────────────────────────────────────────────────

/**
 * TimeSlot — a concrete, bookable time slot generated from a Schedule.
 * SOLID (SRP): Only represents a single bookable unit of a doctor's calendar.
 */
@Entity
@Table(
    name = "time_slots",
    schema = "doctor_schema",
    indexes = {
        @Index(name = "idx_slot_doctor_date", columnList = "doctor_id, slot_date"),
        @Index(name = "idx_slot_booked",      columnList = "is_booked")
    }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class TimeSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(name = "clinic_id")
    private Long clinicId;

    @Column(name = "schedule_id")
    private Long scheduleId;

    @Column(name = "slot_date", nullable = false)
    private LocalDate slotDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "is_booked")
    @Builder.Default
    private boolean booked = false;

    @Column(name = "is_blocked")
    @Builder.Default
    private boolean blocked = false;

    /** Set when a booking is confirmed — references appointment_schema.appointments.id */
    @Column(name = "appointment_id", unique = true)
    private Long appointmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consultation_type", length = 20)
    private Schedule.ConsultationType consultationType;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** Optimistic locking — prevents race conditions on concurrent slot booking */
    @Version
    private Long version;
}
