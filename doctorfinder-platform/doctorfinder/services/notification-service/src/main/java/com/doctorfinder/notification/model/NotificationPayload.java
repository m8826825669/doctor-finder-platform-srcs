package com.doctorfinder.notification.model;

import lombok.Builder;

import java.util.Map;

@Builder
public record NotificationPayload(
        NotificationType type,
        String recipientEmail,
        String recipientPhone,
        String fcmToken,
        String subject,
        Map<String, String> data
) {
    public enum NotificationType {
        APPOINTMENT_BOOKED,
        APPOINTMENT_CONFIRMED,
        APPOINTMENT_CANCELLED,
        APPOINTMENT_COMPLETED,
        APPOINTMENT_REMINDER,
        DOCTOR_APPROVED,
        DOCTOR_REGISTRATION,
        PAYMENT_SUCCESS,
        PAYMENT_FAILED,
        REFUND_INITIATED,
        OTP_VERIFICATION,
        WELCOME,
        PASSWORD_RESET
    }
}
