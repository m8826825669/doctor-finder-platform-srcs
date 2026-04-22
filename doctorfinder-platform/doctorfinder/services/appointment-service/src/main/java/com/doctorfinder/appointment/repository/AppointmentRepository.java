package com.doctorfinder.appointment.repository;

import com.doctorfinder.appointment.entity.Appointment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    boolean existsByTimeSlotId(Long timeSlotId);

    Page<Appointment> findByPatientIdOrderByCreatedAtDesc(Long patientId, Pageable pageable);

    Page<Appointment> findByDoctorIdOrderByAppointmentDateAscStartTimeAsc(Long doctorId, Pageable pageable);

    List<Appointment> findByDoctorIdAndAppointmentDate(Long doctorId, LocalDate date);

    List<Appointment> findByAppointmentDateAndReminderSentFalseAndStatusIn(
            LocalDate date, List<Appointment.AppointmentStatus> statuses);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.doctorId = :doctorId AND a.status = 'COMPLETED'")
    long countCompletedByDoctor(@Param("doctorId") Long doctorId);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.patientId = :patientId")
    long countByPatient(@Param("patientId") Long patientId);
}
