package com.doctorfinder.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

/**
 * GatewayConfig — rate limiter key resolvers.
 *
 * ipKeyResolver:   rate limit by IP (for public/auth endpoints)
 * userKeyResolver: rate limit by authenticated user ID (for protected endpoints)
 */
@Configuration
public class GatewayConfig {

    /**
     * Rate-limit public endpoints by client IP address.
     */
    @Bean
    @Primary
    public KeyResolver ipKeyResolver() {
        return exchange -> {
            String ip = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
            if (ip == null || ip.isBlank()) {
                ip = exchange.getRequest().getRemoteAddress() != null
                        ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                        : "unknown";
            }
            // Take first IP if behind multiple proxies
            return Mono.just(ip.split(",")[0].trim());
        };
    }

    /**
     * Rate-limit authenticated endpoints by user ID (injected by AuthFilter).
     * Falls back to IP if user is not authenticated.
     */
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
            if (userId != null && !userId.isBlank()) {
                return Mono.just("user:" + userId);
            }
            // Fallback to IP
            String ip = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
            return Mono.just("ip:" + (ip != null ? ip.split(",")[0].trim() : "unknown"));
        };
    }
}
