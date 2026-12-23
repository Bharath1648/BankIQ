package com.bankiq.auth.dto;

import com.bankiq.auth.validation.AuthInputNormalizer;
import com.bankiq.auth.validation.BcryptLength;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotEmpty @BcryptLength String password) {

    public LoginRequest {
        email = AuthInputNormalizer.email(email);
    }

    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
