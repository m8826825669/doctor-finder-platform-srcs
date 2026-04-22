package com.doctorfinder.auth.service.impl;

import com.doctorfinder.auth.exception.AuthException;
import com.doctorfinder.auth.service.OtpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.UUID;

/**
 * RedisOtpService — stores OTPs in Redis with TTL.
 * SOLID (SRP): Only OTP lifecycle management.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RedisOtpService implements OtpService {

    private static final String OTP_PREFIX          = "otp:";
    private static final String EMAIL_TOKEN_PREFIX  = "email_verify:";
    private static final int    OTP_LENGTH          = 6;
    private static final SecureRandom RANDOM        = new SecureRandom();

    @Value("${jwt.otp-expiry-ms:300000}")
    private long otpExpiryMs;

    private final StringRedisTemplate redisTemplate;

    @Override
    public String generateAndStoreOtp(String identifier) {
        String otp = String.format("%0" + OTP_LENGTH + "d",
                RANDOM.nextInt((int) Math.pow(10, OTP_LENGTH)));
        redisTemplate.opsForValue().set(
                OTP_PREFIX + identifier, otp,
                Duration.ofMillis(otpExpiryMs));
        log.debug("OTP generated for identifier: {}", identifier);
        return otp;
    }

    @Override
    public boolean validateOtp(String identifier, String otp) {
        String stored = redisTemplate.opsForValue().get(OTP_PREFIX + identifier);
        return otp != null && otp.equals(stored);
    }

    @Override
    public void clearOtp(String identifier) {
        redisTemplate.delete(OTP_PREFIX + identifier);
    }

    @Override
    public String generateEmailVerificationToken(String email) {
        String token = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(
                EMAIL_TOKEN_PREFIX + token, email,
                Duration.ofHours(24));
        return token;
    }

    @Override
    public String validateEmailToken(String token) {
        String email = redisTemplate.opsForValue().get(EMAIL_TOKEN_PREFIX + token);
        if (email == null) throw new AuthException("Invalid or expired email verification token");
        redisTemplate.delete(EMAIL_TOKEN_PREFIX + token);
        return email;
    }
}
