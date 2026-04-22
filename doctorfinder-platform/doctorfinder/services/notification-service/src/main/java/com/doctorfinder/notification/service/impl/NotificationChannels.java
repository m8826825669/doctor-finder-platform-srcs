package com.doctorfinder.notification.service.impl;

import com.doctorfinder.notification.model.NotificationPayload;
import com.doctorfinder.notification.service.NotificationChannel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

// ─── Email Channel ────────────────────────────────────────────────────────────

@Service
@RequiredArgsConstructor
@Slf4j
class EmailNotificationChannel implements NotificationChannel {

    private final JavaMailSender mailSender;
    private final EmailTemplateEngine templateEngine;

    @Override
    public String channelName() { return "EMAIL"; }

    @Override
    public boolean supports(NotificationPayload.NotificationType type) {
        // Email supports all notification types
        return true;
    }

    @Override
    @Async
    public boolean send(NotificationPayload payload) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(payload.recipientEmail());
            helper.setFrom("noreply@doctorfinder.com", "DoctorFinder");
            helper.setSubject(payload.subject());
            helper.setText(templateEngine.render(payload), true); // true = HTML

            mailSender.send(message);
            log.info("[EMAIL] Sent '{}' to {}", payload.type(), payload.recipientEmail());
            return true;
        } catch (Exception e) {
            log.error("[EMAIL] Failed to send to {}: {}", payload.recipientEmail(), e.getMessage());
            return false;
        }
    }
}

// ─── SMS Channel (MSG91 — India) ──────────────────────────────────────────────

@Service
@RequiredArgsConstructor
@Slf4j
class SmsNotificationChannel implements NotificationChannel {

    // Injected via constructor — msg91 REST client or Twilio
    private final SmsGatewayClient smsClient;

    @Override
    public String channelName() { return "SMS"; }

    @Override
    public boolean supports(NotificationPayload.NotificationType type) {
        // SMS for critical notifications only — booking, cancellation, OTP
        return switch (type) {
            case APPOINTMENT_BOOKED, APPOINTMENT_CONFIRMED,
                 APPOINTMENT_CANCELLED, APPOINTMENT_REMINDER,
                 OTP_VERIFICATION -> true;
            default -> false;
        };
    }

    @Override
    @Async
    public boolean send(NotificationPayload payload) {
        if (payload.recipientPhone() == null) return false;
        try {
            String message = buildSmsText(payload);
            smsClient.send(payload.recipientPhone(), message);
            log.info("[SMS] Sent '{}' to {}", payload.type(), payload.recipientPhone());
            return true;
        } catch (Exception e) {
            log.error("[SMS] Failed to send to {}: {}", payload.recipientPhone(), e.getMessage());
            return false;
        }
    }

    private String buildSmsText(NotificationPayload payload) {
        return switch (payload.type()) {
            case APPOINTMENT_BOOKED ->
                String.format("DoctorFinder: Appointment booked with Dr. %s on %s at %s. ID: %s",
                        payload.data().get("doctorName"), payload.data().get("date"),
                        payload.data().get("time"), payload.data().get("appointmentId"));
            case APPOINTMENT_CONFIRMED ->
                String.format("DoctorFinder: Your appointment with Dr. %s is confirmed! See you on %s at %s.",
                        payload.data().get("doctorName"), payload.data().get("date"), payload.data().get("time"));
            case APPOINTMENT_CANCELLED ->
                String.format("DoctorFinder: Your appointment with Dr. %s on %s has been cancelled. %s",
                        payload.data().get("doctorName"), payload.data().get("date"),
                        payload.data().get("refundNote") != null ? "Refund initiated." : "");
            case APPOINTMENT_REMINDER ->
                String.format("DoctorFinder Reminder: Appointment with Dr. %s tomorrow at %s. Reply CANCEL to cancel.",
                        payload.data().get("doctorName"), payload.data().get("time"));
            case OTP_VERIFICATION ->
                String.format("DoctorFinder OTP: %s. Valid for 5 minutes. Do not share with anyone.",
                        payload.data().get("otp"));
            default -> "DoctorFinder: You have a new notification. Check the app.";
        };
    }
}

// ─── Push Notification Channel (Firebase) ────────────────────────────────────

@Service
@RequiredArgsConstructor
@Slf4j
class PushNotificationChannel implements NotificationChannel {

    private final FirebaseMessagingClient firebaseClient;

    @Override
    public String channelName() { return "PUSH"; }

    @Override
    public boolean supports(NotificationPayload.NotificationType type) {
        return type != NotificationPayload.NotificationType.OTP_VERIFICATION; // OTP is SMS-only
    }

    @Override
    @Async
    public boolean send(NotificationPayload payload) {
        if (payload.fcmToken() == null) return false;
        try {
            firebaseClient.send(
                    payload.fcmToken(),
                    payload.subject(),
                    buildPushBody(payload),
                    payload.data()
            );
            log.info("[PUSH] Sent '{}' to token ending ...{}", payload.type(),
                    payload.fcmToken().substring(Math.max(0, payload.fcmToken().length() - 10)));
            return true;
        } catch (Exception e) {
            log.error("[PUSH] Failed: {}", e.getMessage());
            return false;
        }
    }

    private String buildPushBody(NotificationPayload payload) {
        return switch (payload.type()) {
            case APPOINTMENT_BOOKED     -> "Your appointment has been booked successfully.";
            case APPOINTMENT_CONFIRMED  -> "Payment confirmed! Your appointment is set.";
            case APPOINTMENT_CANCELLED  -> "Your appointment has been cancelled.";
            case APPOINTMENT_REMINDER   -> "Reminder: You have an appointment tomorrow.";
            case APPOINTMENT_COMPLETED  -> "Thank you for your visit. Please leave a review.";
            case DOCTOR_APPROVED        -> "Your profile has been approved! Start accepting appointments.";
            default -> "You have a new notification.";
        };
    }
}
