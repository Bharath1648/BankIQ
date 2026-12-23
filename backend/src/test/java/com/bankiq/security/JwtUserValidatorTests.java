package com.bankiq.security;

import java.util.Optional;

import com.bankiq.user.entity.User;
import com.bankiq.user.enums.Role;
import com.bankiq.user.enums.UserStatus;
import com.bankiq.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class JwtUserValidatorTests {

    private final UserRepository users = mock(UserRepository.class);
    private final JwtUserValidator validator = new JwtUserValidator(users);

    @Test
    void usesCurrentDatabaseRoleForAnActiveUserWithOneLookup() {
        when(users.findById(42L)).thenReturn(Optional.of(user(Role.EMPLOYEE, UserStatus.ACTIVE)));

        assertEquals(new JwtUserValidator.CurrentUser(42L, Role.EMPLOYEE), validator.validate(verifiedJwt()));
        verify(users).findById(42L);
        verifyNoMoreInteractions(users);
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = {"INACTIVE", "LOCKED"})
    void rejectsNonActiveUsers(UserStatus status) {
        when(users.findById(42L)).thenReturn(Optional.of(user(Role.CUSTOMER, status)));
        assertThrows(BadJwtException.class, () -> validator.validate(verifiedJwt()));
    }

    @Test
    void rejectsNonexistentUsers() {
        when(users.findById(42L)).thenReturn(Optional.empty());
        assertThrows(BadJwtException.class, () -> validator.validate(verifiedJwt()));
    }

    @Test
    void failsClosedWhenTheDatabaseIsUnavailable() {
        when(users.findById(42L)).thenThrow(new DataAccessResourceFailureException("Test database failure"));
        assertThrows(BadJwtException.class, () -> validator.validate(verifiedJwt()));
    }

    private static Jwt verifiedJwt() {
        return Jwt.withTokenValue("test-placeholder").header("alg", "HS256")
                .subject("42").claim("role", "ADMIN").build();
    }

    private static User user(Role role, UserStatus status) {
        return new User("demo@example.com", "unused-test-placeholder", role, status);
    }
}
