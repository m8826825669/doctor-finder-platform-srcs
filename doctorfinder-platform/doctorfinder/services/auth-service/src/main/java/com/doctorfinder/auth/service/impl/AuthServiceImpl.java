package com.doctorfinder.auth.service.impl;

import com.doctorfinder.auth.dto.request.LoginRequest;
import com.doctorfinder.auth.dto.request.RegisterRequest;
import com.doctorfinder.auth.dto.request.ResetPasswordRequest;
import com.doctorfinder.auth.dto.response.AuthResponse;
import com.doctorfinder.auth.dto.response.TokenRefreshResponse;
import com.doctorfinder.auth.entity.User;
import com.doctorfinder.auth.exception.AuthException;
import com.doctorfinder.auth.exception.DuplicateResourceException;
import com.doctorfinder.auth.repository.UserRepository;
import com.doctorfinder.auth.security.JwtTokenProvider;
import com.doctorfinder.auth.service.AuthService;
import com.doctorfinder.auth.service.OtpService;
import com.doctorfinder.auth.event.UserRegisteredEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * AuthServiceImpl — concrete implementation of AuthService.
 *
 * SOLID (SRP): Handles only auth orchestration.
 *              Delegates JWT logic to JwtTokenProvider.
 *              Delegates OTP logic to OtpService.
 *              Delegates Redis operations to StringRedisTemplate.
 * SOLID (DIP): Depends on abstractions (AuthService, OtpService, JwtTokenProvider interfaces).
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AuthServiceImpl implements AuthService {

    private static final String REFRESH_TOKEN_PREFIX = "refresh_token:";
    private static final String BLACKLIST_PREFIX = "blacklist:";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final StringRedisTemplate redisTemplate;
    private final OtpService otpService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    // ─── Register ────────────────────────────────────────────────

    @Override
    public AuthResponse register(RegisterRequest request) {
        validateNewUser(request.email(), request.phone());

        User user = User.builder()
                .name(request.name())
                .email(request.email().toLowerCase().trim())
                .phone(request.phone())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(User.UserRole.valueOf(request.role().toUpperCase()))
                .gender(request.gender() != null ? User.Gender.valueOf(request.gender()) : null)
                .dateOfBirth(request.dateOfBirth())
                .status(User.AccountStatus.ACTIVE)
                .build();

        user = userRepository.save(user);
        log.info("New user registered: id={}, role={}", user.getId(), user.getRole());

        // Publish event — downstream services (user-service, notification-service) react
        kafkaTemplate.send("user.registered", String.valueOf(user.getId()),
                new UserRegisteredEvent(user.getId(), user.getEmail(), user.getName(), user.getRole().name()));

        return buildAuthResponse(user);
    }

    // ─── Login ───────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email().toLowerCase().trim())
                .orElseThrow(() -> new AuthException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthException("Invalid email or password");
        }

        if (user.getStatus() == User.AccountStatus.SUSPENDED) {
            throw new AuthException("Account suspended. Contact support.");
        }

        log.info("User logged in: id={}", user.getId());
        return buildAuthResponse(user);
    }

    // ─── Refresh Token ───────────────────────────────────────────

    @Override
    public TokenRefreshResponse refreshToken(String refreshToken) {
        if (!jwtTokenProvider.validateToken(refreshToken)) {
            throw new AuthException("Invalid or expired refresh token");
        }

        Long userId = jwtTokenProvider.getUserIdFromToken(refreshToken);
        String storedToken = redisTemplate.opsForValue().get(REFRESH_TOKEN_PREFIX + userId);

        if (storedToken == null || !storedToken.equals(refreshToken)) {
            throw new AuthException("Refresh token not found or already used");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthException("User not found"));

        String newAccessToken = jwtTokenProvider.generateAccessToken(user);
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(user);

        // Rotate refresh token
        storeRefreshToken(userId, newRefreshToken);

        return new TokenRefreshResponse(newAccessToken, newRefreshToken);
    }

    // ─── Logout ──────────────────────────────────────────────────

    @Override
    public void logout(Long userId, String accessToken) {
        // Blacklist access token for remaining TTL
        long remainingMs = jwtTokenProvider.getRemainingExpiryMs(accessToken);
        if (remainingMs > 0) {
            redisTemplate.opsForValue().set(
                    BLACKLIST_PREFIX + accessToken, "1",
                    Duration.ofMillis(remainingMs)
            );
        }

        // Remove refresh token
        redisTemplate.delete(REFRESH_TOKEN_PREFIX + userId);
        log.info("User logged out: id={}", userId);
    }

    // ─── Forgot Password ─────────────────────────────────────────

    @Override
    public void forgotPassword(String email) {
        userRepository.findByEmail(email.toLowerCase().trim()).ifPresent(user -> {
            String otp = otpService.generateAndStoreOtp(email);
            kafkaTemplate.send("password.reset.requested", email, otp);
            log.info("Password reset OTP generated for: {}", email);
        });
        // Always return success (security — don't reveal if email exists)
    }

    // ─── Reset Password ──────────────────────────────────────────

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        boolean valid = otpService.validateOtp(request.email(), request.otp());
        if (!valid) {
            throw new AuthException("Invalid or expired OTP");
        }

        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new AuthException("User not found"));

        userRepository.updatePassword(user.getId(), passwordEncoder.encode(request.newPassword()));
        otpService.clearOtp(request.email());

        // Invalidate all existing refresh tokens
        redisTemplate.delete(REFRESH_TOKEN_PREFIX + user.getId());
        log.info("Password reset successful for user id={}", user.getId());
    }

    // ─── Verify Email ────────────────────────────────────────────

    @Override
    public void verifyEmail(String token) {
        String email = otpService.validateEmailToken(token);
        userRepository.markEmailVerified(email);
        log.info("Email verified for: {}", email);
    }

    // ─── Private Helpers ─────────────────────────────────────────

    private void validateNewUser(String email, String phone) {
        if (userRepository.existsByEmail(email.toLowerCase().trim())) {
            throw new DuplicateResourceException("Email already registered");
        }
        if (userRepository.existsByPhone(phone)) {
            throw new DuplicateResourceException("Phone number already registered");
        }
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtTokenProvider.generateAccessToken(user);
        String refreshToken = jwtTokenProvider.generateRefreshToken(user);
        storeRefreshToken(user.getId(), refreshToken);

        return new AuthResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name(),
                accessToken,
                refreshToken,
                user.getStatus().name()
        );
    }

    private void storeRefreshToken(Long userId, String refreshToken) {
        redisTemplate.opsForValue().set(
                REFRESH_TOKEN_PREFIX + userId,
                refreshToken,
                7, TimeUnit.DAYS
        );
    }
}
