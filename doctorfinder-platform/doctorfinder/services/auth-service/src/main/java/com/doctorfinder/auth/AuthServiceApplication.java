package com.doctorfinder.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * DoctorFinder — Authentication Service
 *
 * Responsibilities:
 *  - User registration (Patient / Doctor / Admin)
 *  - Login with JWT access + refresh token
 *  - Token refresh and invalidation (logout)
 *  - Password reset via OTP (email)
 *  - OTP-based login (SMS — India market)
 */
@SpringBootApplication
@EnableCaching
@EnableAsync
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
