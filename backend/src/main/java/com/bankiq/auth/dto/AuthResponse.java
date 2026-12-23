package com.bankiq.auth.dto;

import com.bankiq.user.enums.Role;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, Long userId, Role role) {

    @Override
    public String toString() {
        return "AuthResponse[accessToken=redacted]";
    }
}
