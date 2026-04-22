package com.doctorfinder.auth.service;

import com.doctorfinder.auth.dto.request.LoginRequest;
import com.doctorfinder.auth.dto.request.RegisterRequest;
import com.doctorfinder.auth.dto.request.ResetPasswordRequest;
import com.doctorfinder.auth.dto.response.AuthResponse;
import com.doctorfinder.auth.dto.response.TokenRefreshResponse;

/**
 * AuthService — defines the contract for all authentication operations.
 *
 * SOLID (ISP): This interface only contains auth-specific operations.
 * SOLID (DIP): Controllers and other consumers depend on this abstraction,
 *              not the concrete AuthServiceImpl.
 */
public interface AuthService {

    /**
     * Registers a new user (PATIENT or DOCTOR).
     * Publishes user.registered event to Kafka after successful registration.
     */
    AuthResponse register(RegisterRequest request);

    /**
     * Authenticates a user and returns JWT access + refresh tokens.
     */
    AuthResponse login(LoginRequest request);

    /**
     * Generates a new access token using a valid refresh token.
     */
    TokenRefreshResponse refreshToken(String refreshToken);

    /**
     * Invalidates the user's refresh token — effectively logs them out.
     * Blacklists the access token in Redis for its remaining TTL.
     */
    void logout(Long userId, String accessToken);

    /**
     * Initiates OTP-based password reset — sends OTP to registered email.
     */
    void forgotPassword(String email);

    /**
     * Validates OTP and sets new password.
     */
    void resetPassword(ResetPasswordRequest request);

    /**
     * Verifies email via token sent during registration.
     */
    void verifyEmail(String token);
}
