package com.bankiq.auth.dto;

import com.bankiq.user.enums.Role;

public record RegisterResponse(String message, Long userId, String email, Role role) {
}
