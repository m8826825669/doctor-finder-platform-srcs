package com.doctorfinder.auth.event;

import java.time.LocalDateTime;

/**
 * UserRegisteredEvent — published to Kafka topic "user.registered"
 * when a new user completes registration.
 *
 * Consumers: user-service (create profile), notification-service (welcome email)
 */
public record UserRegisteredEvent(
        Long userId,
        String email,
        String name,
        String role,
        LocalDateTime registeredAt
) {
    public UserRegisteredEvent(Long userId, String email, String name, String role) {
        this(userId, email, name, role, LocalDateTime.now());
    }
}
