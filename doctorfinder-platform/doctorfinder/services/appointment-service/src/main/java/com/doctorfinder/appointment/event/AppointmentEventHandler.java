package com.doctorfinder.appointment.event;

import com.doctorfinder.appointment.entity.Appointment;
import com.doctorfinder.appointment.service.AppointmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

// ─── AppointmentEvent (Outbound) ──────────────────────────────────────────────

record AppointmentEvent(
        Long appointmentId,
        Long patientId,
        Long doctorId,
        Long clinicId,
        Long timeSlotId,
        LocalDate appointmentDate,
        LocalTime startTime,
        String status,
        String consultationType,
        LocalDateTime eventTime
) {
    static AppointmentEvent from(Appointment a, String status) {
        return new AppointmentEvent(
                a.getId(), a.getPatientId(), a.getDoctorId(), a.getClinicId(),
                a.getTimeSlotId(), a.getAppointmentDate(), a.getStartTime(),
                status, a.getConsultationType().name(), LocalDateTime.now()
        );
    }
}

// ─── PaymentEvent (Inbound) ───────────────────────────────────────────────────

record PaymentEvent(
        Long paymentId,
        Long appointmentId,
        String status,   // SUCCESS | FAILED | REFUNDED
        LocalDateTime eventTime
) {}

// ─── PaymentEventListener ─────────────────────────────────────────────────────

/**
 * PaymentEventListener — reacts to payment outcomes.
 * Implements the Choreography Saga pattern (Improvement #6 from master guide).
 *
 * payment.success → confirm appointment
 * payment.failed  → cancel appointment + release slot
 */
@Component
@RequiredArgsConstructor
@Slf4j
class PaymentEventListener {

    private final AppointmentService appointmentService;

    @KafkaListener(topics = "payment.success", groupId = "appointment-service-group",
                   containerFactory = "kafkaListenerContainerFactory")
    public void handlePaymentSuccess(
            @Payload PaymentEvent event,
            @Header(KafkaHeaders.RECEIVED_KEY) String key) {
        log.info("Payment success received for appointment: {}", event.appointmentId());
        try {
            appointmentService.confirmAppointment(event.appointmentId());
        } catch (Exception e) {
            log.error("Failed to confirm appointment {} after payment success: {}",
                    event.appointmentId(), e.getMessage());
            // TODO: Send to dead-letter topic for manual review
        }
    }

    @KafkaListener(topics = "payment.failed", groupId = "appointment-service-group",
                   containerFactory = "kafkaListenerContainerFactory")
    public void handlePaymentFailure(
            @Payload PaymentEvent event,
            @Header(KafkaHeaders.RECEIVED_KEY) String key) {
        log.info("Payment failure received for appointment: {}", event.appointmentId());
        try {
            appointmentService.handlePaymentFailure(event.appointmentId());
        } catch (Exception e) {
            log.error("Failed to cancel appointment {} after payment failure: {}",
                    event.appointmentId(), e.getMessage());
        }
    }
}
