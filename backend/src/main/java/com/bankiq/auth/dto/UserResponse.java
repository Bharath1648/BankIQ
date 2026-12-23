package com.bankiq.auth.dto;

import com.bankiq.user.enums.Role;
import com.bankiq.user.enums.UserStatus;

public record UserResponse(Long userId, String email, Role role, UserStatus status) {
}
