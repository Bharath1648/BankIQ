package com.bankiq.auth.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.bankiq.auth.validation.AuthInputNormalizer;
import com.bankiq.auth.validation.BcryptLength;
import com.bankiq.auth.validation.MinimumAge;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.CodePointLength;

public record RegisterRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Pattern(regexp = AuthInputNormalizer.INDIAN_MOBILE,
                message = "must be a supported Indian mobile number") String phone,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @CodePointLength(min = 12) @BcryptLength String password,
        @NotNull @MinimumAge LocalDate dateOfBirth,
        @NotBlank @Size(max = 500) String address,
        @Size(max = 120) String occupation,
        @PositiveOrZero @Digits(integer = 17, fraction = 2) BigDecimal monthlyIncome) {

    public RegisterRequest {
        firstName = AuthInputNormalizer.profileText(firstName);
        lastName = AuthInputNormalizer.profileText(lastName);
        email = AuthInputNormalizer.email(email);
        phone = AuthInputNormalizer.phone(phone);
        address = AuthInputNormalizer.profileText(address);
        occupation = AuthInputNormalizer.profileText(occupation);
    }

    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
