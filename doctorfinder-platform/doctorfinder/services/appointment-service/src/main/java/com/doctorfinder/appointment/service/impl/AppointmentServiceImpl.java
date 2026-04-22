package com.doctorfinder.appointment.service.impl;

import com.doctorfinder.appointment.client.DoctorServiceClient;
import com.doctorfinder.appointment.dto.request.BookAppointmentRequest;
import com.doctorfinder.appointment.dto.request.CancelAppointmentRequest;
import com.doctorfinder.appointment.dto.response.AppointmentResponse;
import com.doctorfinder.appointment.entity.Appointment;
import com.doctorfinder.appointment.event.AppointmentEvent;
import com.doctorfinder.appointment.exception.AppointmentNotFoundException;
import com.doctorfinder.appointment.exception.SlotUnavailableException;
import com.doctorfinder.appointment.exception.UnauthorizedException;
import com.doctorfinder.appointment.repository.AppointmentRepository;
import com.doctorfinder.appointment.service.AppointmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * AppointmentServiceImpl — the heart of the booking platform.
 *
 * KEY DESIGN: Uses Redisson distributed lock (Redis) to prevent race conditions.
 * Why Redisson over plain Redis SETNX?
 *   - Handles lock expiry automatically
 *   - Watchdog re-extends lock TTL if operation takes longer than expected
 *   - Handles Redis cluster failover correctly
 *   - Supports fair locking (FIFO queue)
 *
 * SOLID (SRP): Booking orchestration only.
 *              HTTP calls to doctor-service via DoctorServiceClient (Feign).
 *              Events published to Kafka for downstream services.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AppointmentServiceImpl implements AppointmentService {

    private static final String SLOT_LOCK_PREFIX  = "slot_lock:";
    private static final long   LOCK_WAIT_SECONDS  = 3;
    private static final long   LOCK_LEASE_SECONDS = 30;

    private final AppointmentRepository appointmentRepository;
    private final RedissonClient redissonClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final DoctorServiceClient doctorServiceClient;

    // ─── Book Appointment ─────────────────────────────────────────────────────

    /**
     * Thread-safe appointment booking using Redisson distributed lock.
     *
     * The lock key is "slot_lock:{slotId}" — ensures only one booking
     * attempt proceeds for any given slot at a time, even across
     * multiple appointment-service instances (horizontal scaling).
     */
    @Override
    public AppointmentResponse book(BookAppointmentRequest request, Long patientId) {
        String lockKey = SLOT_LOCK_PREFIX + request.timeSlotId();
        RLock lock = redissonClient.getLock(lockKey);

        try {
            // Try to acquire lock — wait max 3s, auto-release after 30s
            boolean acquired = lock.tryLock(LOCK_WAIT_SECONDS, LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
            if (!acquired) {
                throw new SlotUnavailableException(
                        "This slot is being booked by another user. Please try again.");
            }

            return executeBooking(request, patientId);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SlotUnavailableException("Booking interrupted. Please try again.");
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private AppointmentResponse executeBooking(BookAppointmentRequest request, Long patientId) {
        // 1. Check if slot already booked (DB-level guard)
        if (appointmentRepository.existsByTimeSlotId(request.timeSlotId())) {
            throw new SlotUnavailableException("Slot is already booked");
        }

        // 2. Lock the slot in doctor-service (via Feign REST call)
        boolean slotLocked = doctorServiceClient.lockSlot(request.timeSlotId(), -1L); // temp ID
        if (!slotLocked) {
            throw new SlotUnavailableException("Slot is no longer available");
        }

        // 3. Create appointment record
        Appointment appointment = Appointment.builder()
                .patientId(patientId)
                .doctorId(request.doctorId())
                .clinicId(request.clinicId())
                .timeSlotId(request.timeSlotId())
                .appointmentDate(request.date())
                .startTime(request.startTime())
                .endTime(request.endTime())
                .consultationType(Appointment.ConsultationType.valueOf(request.consultationType()))
                .patientNotes(request.patientNotes())
                .status(Appointment.AppointmentStatus.BOOKED)
                .build();

        appointment = appointmentRepository.save(appointment);

        // 4. Update doctor-service slot with actual appointment ID
        doctorServiceClient.lockSlot(request.timeSlotId(), appointment.getId());

        // 5. Publish booking event → payment-service, notification-service react
        kafkaTemplate.send("appointment.booked", String.valueOf(appointment.getId()),
                AppointmentEvent.from(appointment, "BOOKED"));

        log.info("Appointment booked: id={}, patient={}, doctor={}, slot={}",
                appointment.getId(), patientId, request.doctorId(), request.timeSlotId());

        return toResponse(appointment);
    }

    // ─── Read Operations ──────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AppointmentResponse getById(Long appointmentId, Long requestingUserId) {
        Appointment appt = getOrThrow(appointmentId);
        validateAccess(appt, requestingUserId);
        return toResponse(appt);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getPatientAppointments(Long patientId, Pageable pageable) {
        return appointmentRepository.findByPatientIdOrderByCreatedAtDesc(patientId, pageable)
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getDoctorAppointments(Long doctorId, Pageable pageable) {
        return appointmentRepository.findByDoctorIdOrderByAppointmentDateAscStartTimeAsc(doctorId, pageable)
                .map(this::toResponse);
    }

    // ─── Cancel ───────────────────────────────────────────────────────────────

    @Override
    public AppointmentResponse cancel(Long appointmentId, CancelAppointmentRequest request, Long requestingUserId) {
        Appointment appt = getOrThrow(appointmentId);
        validateAccess(appt, requestingUserId);

        if (!appt.isCancellable()) {
            throw new IllegalStateException("Appointment cannot be cancelled in status: " + appt.getStatus());
        }

        appt.setStatus(Appointment.AppointmentStatus.CANCELLED);
        appt.setCancellationReason(request.reason());
        appt.setCancelledBy(request.cancelledBy());
        appt = appointmentRepository.save(appt);

        // Release slot in doctor-service
        doctorServiceClient.releaseSlot(appt.getTimeSlotId());

        // Publish → payment-service (refund) + notification-service
        kafkaTemplate.send("appointment.cancelled", String.valueOf(appointmentId),
                AppointmentEvent.from(appt, "CANCELLED"));

        log.info("Appointment {} cancelled by user {}", appointmentId, requestingUserId);
        return toResponse(appt);
    }

    // ─── Complete ─────────────────────────────────────────────────────────────

    @Override
    public AppointmentResponse complete(Long appointmentId, Long doctorUserId, String doctorNotes) {
        Appointment appt = getOrThrow(appointmentId);

        if (!appt.isCompletable()) {
            throw new IllegalStateException("Cannot complete appointment in status: " + appt.getStatus());
        }

        appt.setStatus(Appointment.AppointmentStatus.COMPLETED);
        appt.setDoctorNotes(doctorNotes);
        appt = appointmentRepository.save(appt);

        // Publish → notification-service (send prescription/follow-up prompt)
        kafkaTemplate.send("appointment.completed", String.valueOf(appointmentId),
                AppointmentEvent.from(appt, "COMPLETED"));

        return toResponse(appt);
    }

    // ─── Kafka Event Handlers ─────────────────────────────────────────────────

    @Override
    public void confirmAppointment(Long appointmentId) {
        appointmentRepository.findById(appointmentId).ifPresent(appt -> {
            appt.setStatus(Appointment.AppointmentStatus.CONFIRMED);
            appointmentRepository.save(appt);
            kafkaTemplate.send("appointment.confirmed", String.valueOf(appointmentId),
                    AppointmentEvent.from(appt, "CONFIRMED"));
            log.info("Appointment {} confirmed after payment", appointmentId);
        });
    }

    @Override
    public void handlePaymentFailure(Long appointmentId) {
        appointmentRepository.findById(appointmentId).ifPresent(appt -> {
            appt.setStatus(Appointment.AppointmentStatus.CANCELLED);
            appt.setCancellationReason("Payment failed");
            appt.setCancelledBy("SYSTEM");
            appointmentRepository.save(appt);

            doctorServiceClient.releaseSlot(appt.getTimeSlotId());
            log.info("Appointment {} cancelled due to payment failure", appointmentId);
        });
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private Appointment getOrThrow(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
    }

    private void validateAccess(Appointment appt, Long userId) {
        if (!appt.getPatientId().equals(userId) && !appt.getDoctorId().equals(userId)) {
            throw new UnauthorizedException("Access denied to appointment: " + appt.getId());
        }
    }

    private AppointmentResponse toResponse(Appointment a) {
        return new AppointmentResponse(
                a.getId(), a.getPatientId(), a.getDoctorId(), a.getClinicId(),
                a.getTimeSlotId(), a.getAppointmentDate(), a.getStartTime(), a.getEndTime(),
                a.getStatus().name(), a.getConsultationType().name(),
                a.getPatientNotes(), a.getDoctorNotes(), a.getCancellationReason(),
                a.getCreatedAt()
        );
    }
}
