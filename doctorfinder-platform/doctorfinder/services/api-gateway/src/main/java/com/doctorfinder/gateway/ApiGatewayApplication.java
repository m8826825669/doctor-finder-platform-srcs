package com.doctorfinder.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * DoctorFinder API Gateway
 *
 * Single entry point for all client traffic.
 * Responsibilities:
 *  - JWT authentication (AuthFilter)
 *  - Rate limiting per IP and per user (Redis token bucket)
 *  - CORS handling
 *  - Request routing to downstream microservices
 *  - Circuit breaking (Resilience4j)
 */
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
