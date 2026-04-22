package com.doctorfinder.auth.dto.response;
public record AuthResponse(Long userId, String name, String email, String role, String accessToken, String refreshToken, String accountStatus) {}
