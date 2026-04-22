package com.doctorfinder.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * NotificationService — event-driven notification dispatcher.
 *
 * Consumes Kafka topics and dispatches:
 *  - Email (Spring Mail / SendGrid)
 *  - SMS (Twilio / MSG91 for India)
 *  - Push Notifications (Firebase Cloud Messaging)
 *
 * SOLID (OCP): New notification channels added by implementing NotificationChannel.
 *              No existing code changes required.
 */
@SpringBootApplication
@EnableAsync
public class NotificationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
