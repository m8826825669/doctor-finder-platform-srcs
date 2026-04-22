package com.doctorfinder.notification.listener;

import com.doctorfinder.notification.model.NotificationPayload;
import com.doctorfinder.notification.service.NotificationDispatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * NotificationEventListener — Kafka consumer for all platform events.
 *
 * SOLID (SRP): Only responsible for receiving events and dispatching to NotificationDispatcher.
 *              Building the payload and choosing channels is the dispatcher's job.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private final NotificationDispatcher dispatcher;

    // ─── Appointment Events ───────────────────────────────────────────────────

    @KafkaListener(topics = "appointment.booked", groupId = "notification-service-group")
    public void onAppointmentBooked(@Payload AppointmentEvent event,
                                    @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.info("Notification trigger: appointment.booked for appt {}", event.appointmentId());
        dispatcher.dispatch(NotificationPayload.builder()
                .type(NotificationPayload.NotificationType.APPOINTMENT_BOOKED)
                .recipientEmail(event.patientEmail())
                .recipientPhone(event.patientPhone())
                .fcmToken(event.patientFcmToken())
                .subject("Appointment Booked — DoctorFinder")
                .data(Map.of(
                        "patientName",    event.patientName(),
                        "doctorName",     event.doctorName(),
                        "appointmentId",  String.valueOf(event.appointmentId()),
                        "date",           event.date(),
                        "time",           event.time(),
                        "clinicName",     event.clinicName() != null ? event.clinicName() : "Online",
                        "consultationType", event.consultationType()
                ))
                .build());
    }

    @KafkaListener(topics = "appointment.confirmed", groupId = "notification-service-group")
    public void onAppointmentConfirmed(@Payload AppointmentEvent event) {
        log.info("Notification trigger: appointment.confirmed for appt {}", event.appointmentId());
        dispatcher.dispatch(NotificationPayload.builder()
                .type(NotificationPayload.NotificationType.APPOINTMENT_CONFIRMED)
                .recipientEmail(event.patientEmail())
                .recipientPhone(event.patientPhone())
                .fcmToken(event.patientFcmToken())
                .subject("Appointment Confirmed — DoctorFinder")
                .data(Map.of(
                        "patientName",   event.patientName(),
                        "doctorName",    event.doctorName(),
                        "appointmentId", String.valueOf(event.appointmentId()),
                        "date",          event.date(),
                        "time",          event.time()
                ))
                .build());
    }

    @KafkaListener(topics = "appointment.cancelled", groupId = "notification-service-group")
    public void onAppointmentCancelled(@Payload AppointmentEvent event) {
        log.info("Notification trigger: appointment.cancelled for appt {}", event.appointmentId());

        // Notify both patient AND doctor
        dispatcher.dispatch(NotificationPayload.builder()
                .type(NotificationPayload.NotificationType.APPOINTMENT_CANCELLED)
                .recipientEmail(event.patientEmail())
                .recipientPhone(event.patientPhone())
                .fcmToken(event.patientFcmToken())
                .subject("Appointment Cancelled — DoctorFinder")
                .data(Map.of(
                        "patientName", event.patientName(),
                        "doctorName",  event.doctorName(),
                        "date",        event.date(),
                        "refundNote",  event.refundEligible() ? "Refund will be processed in 3-5 days." : ""
                ))
                .build());

        // Also notify doctor
        dispatcher.dispatch(NotificationPayload.builder()
                .type(NotificationPayload.NotificationType.APPOINTMENT_CANCELLED)
                .recipientEmail(event.doctorEmail())
                .recipientPhone(event.doctorPhone())
                .subject("Appointment Cancellation — DoctorFinder")
                .data(Map.of(
                        "patientName", event.patientName(),
                        "date",        event.date(),
                        "time",        event.time()
                ))
                .build());
    }

    @KafkaListener(topics = "appointment.completed", groupId = "notification-service-group")
    public void onAppointmentCompleted(@Payload AppointmentEvent event) {
        // Prompt patient to leave a review
        dispatcher.dispatch(NotificationPayload.builder()
                .type(NotificationPayload.NotificationType.APPOINTMENT_COMPLETED)
                .recipientEmail(event.patientEmail())
                .fcmToken(event.patientFcmToken())
                .subject("How was your visit with Dr. " + event.doctorName() + "?")
                .data(Map.of(
                        "patientName",   event.patientName(),
                        "doctorName",    event.doctorName(),
                        "appointmentId", String.valueOf(event.appointmentId()),
                        "reviewUrl",     "https://doctorfinder.com/review/" + event.appointmentId()
                ))
                .build());
    }

    // ─── Doctor Events ────────────────────────────────────────────────────────

    @KafkaListener(topics = "doctor.approved", groupId = "notification-service-group")
    public void onDoctorApproved(@Payload DoctorEvent event) {
        dispatcher.dispatch(NotificationPayload.builder()
                .type(NotificationPayload.NotificationType.DOCTOR_APPROVED)
                .recipientEmail(event.doctorEmail())
                .subject("Your DoctorFinder Profile is Approved!")
                .data(Map.of(
                        "doctorName",   event.doctorName(),
                        "dashboardUrl", "https://doctorfinder.com/doctor/dashboard"
                ))
                .build());
    }

    // ─── Payment Events ───────────────────────────────────────────────────────

    @KafkaListener(topics = "payment.refund.initiated", groupId = "notification-service-group")
    public void onRefundInitiated(@Payload PaymentEvent event) {
        dispatcher.dispatch(NotificationPayload.builder()
                .type(NotificationPayload.NotificationType.REFUND_INITIATED)
                .recipientEmail(event.patientEmail())
                .recipientPhone(event.patientPhone())
                .subject("Refund Initiated — DoctorFinder")
                .data(Map.of(
                        "amount",    event.amount().toString(),
                        "refundId",  event.refundId(),
                        "timeline",  "3-5 business days"
                ))
                .build());
    }

    // ─── Event Records (inbound Kafka payloads) ───────────────────────────────

    record AppointmentEvent(
            Long appointmentId, String patientEmail, String patientPhone,
            String patientName, String patientFcmToken,
            String doctorName, String doctorEmail, String doctorPhone,
            String date, String time, String clinicName,
            String consultationType, boolean refundEligible
    ) {}

    record DoctorEvent(Long doctorId, String doctorName, String doctorEmail) {}

    record PaymentEvent(
            Long paymentId, Long appointmentId,
            String patientEmail, String patientPhone,
            java.math.BigDecimal amount, String refundId
    ) {}
}
