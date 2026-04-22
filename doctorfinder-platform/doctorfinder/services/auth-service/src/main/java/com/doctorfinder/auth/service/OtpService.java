package com.doctorfinder.auth.service;

/**
 * OtpService — contract for OTP generation, validation, and storage.
 * SOLID (ISP): Focused only on OTP concerns.
 */
public interface OtpService {
    String generateAndStoreOtp(String identifier);
    boolean validateOtp(String identifier, String otp);
    void clearOtp(String identifier);
    String validateEmailToken(String token);
    String generateEmailVerificationToken(String email);
}
