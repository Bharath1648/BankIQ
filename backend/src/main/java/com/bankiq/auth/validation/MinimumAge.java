package com.bankiq.auth.validation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.LocalDate;
import java.time.ZoneOffset;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MinimumAge.Validator.class)
public @interface MinimumAge {

    String message() default "must be a supported date of birth and at least 18 years ago";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<MinimumAge, LocalDate> {

        @Override
        public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
            LocalDate today = LocalDate.now(context.getClockProvider().getClock().withZone(ZoneOffset.UTC));
            return value == null || (!value.isBefore(LocalDate.of(1000, 1, 1))
                    && !value.isAfter(today.minusYears(18)));
        }
    }
}
