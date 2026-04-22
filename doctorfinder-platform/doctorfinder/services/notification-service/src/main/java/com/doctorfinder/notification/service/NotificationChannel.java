package com.doctorfinder.notification.service;

import com.doctorfinder.notification.model.NotificationPayload;

/**
 * NotificationChannel — abstraction over any delivery channel.
 *
 * SOLID (OCP): Add WhatsApp, in-app, Slack without changing existing channels.
 * SOLID (ISP): Each channel only implements what it can support.
 */
public interface NotificationChannel {

    /**
     * Returns the channel name (e.g., "EMAIL", "SMS", "PUSH").
     * Used for routing and logging.
     */
    String channelName();

    /**
     * Sends the notification. Implementations handle their own retry logic.
     * @return true if sent successfully
     */
    boolean send(NotificationPayload payload);

    /**
     * Whether this channel supports the given notification type.
     * Allows selective routing.
     */
    boolean supports(NotificationPayload.NotificationType type);
}
