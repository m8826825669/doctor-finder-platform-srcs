package com.doctorfinder.notification.service;

import com.doctorfinder.notification.model.NotificationPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * NotificationDispatcher — routes a payload to ALL applicable channels.
 *
 * SOLID (OCP): New channels auto-discovered from Spring context — no code change here.
 * SOLID (DIP): Depends on List<NotificationChannel> (abstractions), not concrete channels.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationDispatcher {

    private final List<NotificationChannel> channels;

    public void dispatch(NotificationPayload payload) {
        channels.stream()
                .filter(channel -> channel.supports(payload.type()))
                .forEach(channel -> {
                    try {
                        boolean sent = channel.send(payload);
                        log.debug("[{}] Dispatch result for {}: {}", channel.channelName(), payload.type(), sent);
                    } catch (Exception e) {
                        log.error("[{}] Channel error for {}: {}", channel.channelName(), payload.type(), e.getMessage());
                        // Don't rethrow — other channels should still send
                    }
                });
    }
}
