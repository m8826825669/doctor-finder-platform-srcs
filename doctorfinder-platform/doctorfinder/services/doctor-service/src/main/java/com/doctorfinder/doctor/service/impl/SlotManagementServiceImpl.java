package com.doctorfinder.doctor.service.impl;

import com.doctorfinder.doctor.dto.request.ScheduleRequest;
import com.doctorfinder.doctor.dto.response.ScheduleResponse;
import com.doctorfinder.doctor.dto.response.TimeSlotResponse;
import com.doctorfinder.doctor.entity.Doctor;
import com.doctorfinder.doctor.entity.Schedule;
import com.doctorfinder.doctor.entity.TimeSlot;
import com.doctorfinder.doctor.exception.DoctorNotFoundException;
import com.doctorfinder.doctor.exception.SlotConflictException;
import com.doctorfinder.doctor.repository.DoctorRepository;
import com.doctorfinder.doctor.repository.ScheduleRepository;
import com.doctorfinder.doctor.repository.TimeSlotRepository;
import com.doctorfinder.doctor.service.SlotManagementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * SlotManagementServiceImpl — handles schedule setup and concrete slot generation.
 *
 * KEY ALGORITHM: generateSlotsForSchedule() takes a recurring weekly schedule
 * and materializes concrete TimeSlot rows for each future occurrence.
 *
 * SOLID (SRP): Only slot lifecycle management.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class SlotManagementServiceImpl implements SlotManagementService {

    private final DoctorRepository doctorRepository;
    private final ScheduleRepository scheduleRepository;
    private final TimeSlotRepository timeSlotRepository;

    // ─── Schedule Creation ────────────────────────────────────────────────────

    @Override
    public ScheduleResponse createSchedule(Long doctorId, ScheduleRequest request) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new DoctorNotFoundException("Doctor not found: " + doctorId));

        Schedule schedule = Schedule.builder()
                .doctor(doctor)
                .clinicId(request.clinicId())
                .dayOfWeek(request.dayOfWeek())
                .startTime(request.startTime())
                .endTime(request.endTime())
                .slotDurationMinutes(request.slotDurationMinutes())
                .maxPatients(request.maxPatients())
                .consultationType(Schedule.ConsultationType.valueOf(request.consultationType()))
                .active(true)
                .build();

        schedule = scheduleRepository.save(schedule);

        // Immediately generate slots for the next 30 days
        generateSlotsForSchedule(schedule, LocalDate.now(), LocalDate.now().plusDays(30));

        log.info("Schedule created for doctor {} on day {}", doctorId, request.dayOfWeek());
        return toScheduleResponse(schedule);
    }

    // ─── Slot Availability ────────────────────────────────────────────────────

    @Override
    @Cacheable(value = "available-slots", key = "#doctorId + ':' + #date")
    @Transactional(readOnly = true)
    public List<TimeSlotResponse> getAvailableSlots(Long doctorId, LocalDate date) {
        return timeSlotRepository
                .findByDoctorIdAndSlotDateAndBookedFalseAndBlockedFalse(doctorId, date)
                .stream()
                .map(this::toTimeSlotResponse)
                .collect(Collectors.toList());
    }

    // ─── Slot Locking (called by appointment-service) ────────────────────────

    /**
     * Attempts to lock a slot for booking.
     * Uses optimistic locking (@Version on TimeSlot) to prevent race conditions.
     * Returns false if slot is already taken (concurrent booking).
     */
    @Override
    @CacheEvict(value = "available-slots", key = "#result ? #slotId : 'none'")
    public boolean lockSlot(Long slotId, Long appointmentId) {
        try {
            TimeSlot slot = timeSlotRepository.findById(slotId)
                    .orElseThrow(() -> new SlotConflictException("Slot not found: " + slotId));

            if (slot.isBooked() || slot.isBlocked()) {
                log.warn("Slot {} already taken", slotId);
                return false;
            }

            slot.setBooked(true);
            slot.setAppointmentId(appointmentId);
            timeSlotRepository.save(slot); // @Version triggers OptimisticLockException if concurrent

            log.info("Slot {} locked for appointment {}", slotId, appointmentId);
            return true;

        } catch (Exception e) {
            log.warn("Slot {} lock failed (concurrent booking): {}", slotId, e.getMessage());
            return false;
        }
    }

    @Override
    @CacheEvict(value = "available-slots", key = "#slotId")
    public void releaseSlot(Long slotId) {
        timeSlotRepository.findById(slotId).ifPresent(slot -> {
            slot.setBooked(false);
            slot.setAppointmentId(null);
            timeSlotRepository.save(slot);
            log.info("Slot {} released", slotId);
        });
    }

    @Override
    public void confirmSlot(Long slotId, Long appointmentId) {
        // Slot was already marked booked during lock — just log confirmation
        log.info("Slot {} confirmed for appointment {}", slotId, appointmentId);
    }

    @Override
    public void blockSlot(Long slotId, Long doctorId) {
        TimeSlot slot = timeSlotRepository.findById(slotId)
                .orElseThrow(() -> new SlotConflictException("Slot not found"));
        if (!slot.getDoctorId().equals(doctorId)) {
            throw new UnauthorizedSlotAccessException("Cannot block another doctor's slot");
        }
        slot.setBlocked(true);
        timeSlotRepository.save(slot);
    }

    // ─── Scheduled Slot Generation ────────────────────────────────────────────

    /**
     * Runs daily at midnight — generates slots for the next 30 days
     * for all active schedules that don't have slots yet.
     */
    @Override
    @Scheduled(cron = "0 0 0 * * *")
    public void generateSlotsForNextDays(int days) {
        LocalDate from = LocalDate.now();
        LocalDate to = from.plusDays(days);

        List<Schedule> activeSchedules = scheduleRepository.findAllByActiveTrue();
        log.info("Generating slots for {} schedules from {} to {}", activeSchedules.size(), from, to);

        for (Schedule schedule : activeSchedules) {
            generateSlotsForSchedule(schedule, from, to);
        }
    }

    // ─── Core Slot Generation Algorithm ──────────────────────────────────────

    /**
     * Materializes TimeSlot rows from a Schedule for a given date range.
     *
     * Algorithm:
     * 1. Find all dates in [from, to] matching the schedule's day-of-week
     * 2. For each date, generate slots from startTime to endTime in slotDuration increments
     * 3. Skip dates that already have slots (idempotent)
     */
    private void generateSlotsForSchedule(Schedule schedule, LocalDate from, LocalDate to) {
        DayOfWeek targetDay = DayOfWeek.of(
                schedule.getDayOfWeek() == 0 ? 7 : schedule.getDayOfWeek()); // 0=Sun fix

        List<TimeSlot> slotsToSave = new ArrayList<>();

        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            if (date.getDayOfWeek() != targetDay) continue;

            // Idempotency check — skip if slots already exist for this date+schedule
            if (timeSlotRepository.existsByScheduleIdAndSlotDate(schedule.getId(), date)) continue;

            // Generate time slots for this date
            LocalTime current = schedule.getStartTime();
            while (current.plusMinutes(schedule.getSlotDurationMinutes()).compareTo(schedule.getEndTime()) <= 0) {
                slotsToSave.add(TimeSlot.builder()
                        .doctorId(schedule.getDoctor().getId())
                        .clinicId(schedule.getClinicId())
                        .scheduleId(schedule.getId())
                        .slotDate(date)
                        .startTime(current)
                        .endTime(current.plusMinutes(schedule.getSlotDurationMinutes()))
                        .booked(false)
                        .blocked(false)
                        .consultationType(schedule.getConsultationType())
                        .build());
                current = current.plusMinutes(schedule.getSlotDurationMinutes());
            }
        }

        if (!slotsToSave.isEmpty()) {
            timeSlotRepository.saveAll(slotsToSave);
            log.debug("Generated {} slots for schedule {}", slotsToSave.size(), schedule.getId());
        }
    }

    // ─── Mappers ──────────────────────────────────────────────────────────────

    private TimeSlotResponse toTimeSlotResponse(TimeSlot slot) {
        return new TimeSlotResponse(
                slot.getId(), slot.getDoctorId(), slot.getClinicId(),
                slot.getSlotDate(), slot.getStartTime(), slot.getEndTime(),
                slot.isBooked(), slot.getConsultationType() != null
                        ? slot.getConsultationType().name() : null
        );
    }

    private ScheduleResponse toScheduleResponse(Schedule schedule) {
        return new ScheduleResponse(
                schedule.getId(), schedule.getDoctor().getId(),
                schedule.getClinicId(), schedule.getDayOfWeek(),
                schedule.getStartTime(), schedule.getEndTime(),
                schedule.getSlotDurationMinutes(), schedule.isActive()
        );
    }

    // Inner exception for slot access control
    static class UnauthorizedSlotAccessException extends RuntimeException {
        UnauthorizedSlotAccessException(String msg) { super(msg); }
    }
}
