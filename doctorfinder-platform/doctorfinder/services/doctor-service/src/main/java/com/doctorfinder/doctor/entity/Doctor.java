package com.doctorfinder.doctor.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Doctor — the central domain entity for the doctor service.
 * Represents a medical professional's profile on the platform.
 */
@Entity
@Table(name = "doctors", schema = "doctor_schema")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** References auth_schema.users.id — cross-schema FK (not enforced at DB level in microservices) */
    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100)
    private String specialization;

    @Column(name = "sub_specialization", length = 100)
    private String subSpecialization;

    @Column(name = "qualification", length = 255)
    private String qualification;

    @Column(name = "experience_years")
    private Integer experienceYears;

    @Column(name = "consultation_fee", precision = 10, scale = 2)
    private BigDecimal consultationFee;

    @Column(name = "online_fee", precision = 10, scale = 2)
    private BigDecimal onlineFee;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(name = "profile_picture_url")
    private String profilePictureUrl;

    @Column(precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "total_reviews")
    @Builder.Default
    private Integer totalReviews = 0;

    @Column(name = "total_appointments")
    @Builder.Default
    private Integer totalAppointments = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private DoctorStatus status = DoctorStatus.PENDING_VERIFICATION;

    /** MCI (Medical Council of India) registration number */
    @Column(name = "mci_number", unique = true, length = 50)
    private String mciNumber;

    @Column(name = "languages_spoken", length = 255)
    private String languagesSpoken;   // comma-separated: "English,Hindi,Punjabi"

    @OneToMany(mappedBy = "doctor", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DoctorClinic> clinics = new ArrayList<>();

    @OneToMany(mappedBy = "doctor", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Schedule> schedules = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum DoctorStatus {
        PENDING_VERIFICATION, VERIFIED, ACTIVE, INACTIVE, SUSPENDED
    }
}
