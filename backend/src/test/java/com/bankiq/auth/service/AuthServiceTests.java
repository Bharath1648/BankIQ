package com.bankiq.auth.service;

import java.time.LocalDate;

import com.bankiq.audit.service.AuditService;
import com.bankiq.auth.dto.RegisterRequest;
import com.bankiq.common.exception.DuplicateResourceException;
import com.bankiq.customer.entity.Customer;
import com.bankiq.customer.repository.CustomerRepository;
import com.bankiq.user.entity.User;
import com.bankiq.user.enums.Role;
import com.bankiq.user.enums.UserStatus;
import com.bankiq.user.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTests {

    private final UserRepository users = mock(UserRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AuthService service = new AuthService(users, customers, encoder, audit);

    @Test
    void registersAnActiveCustomerWithHashedPasswordAndAuditsTheAssociatedProfile() {
        var request = request();
        stubUserSave();
        when(customers.saveAndFlush(any(Customer.class))).thenAnswer(invocation -> {
            Customer profile = invocation.getArgument(0);
            User user = profile.getUser();
            assertEquals(101L, user.getId());
            assertEquals(UserStatus.ACTIVE, user.getStatus());
            assertEquals(Role.CUSTOMER, user.getRole());
            assertTrue(encoder.matches(request.password(), user.getPasswordHash()));
            assertEquals("9000000001", profile.getPhone());
            assertNull(profile.getOccupation());
            assertNull(profile.getMonthlyIncome());
            ReflectionTestUtils.setField(profile, "id", 202L);
            return profile;
        });

        var result = service.register(request);

        assertEquals(101L, result.userId());
        assertEquals(Role.CUSTOMER, result.role());
        assertEquals("customer@example.com", result.email());
        verify(audit).recordCustomerRegistration(101L, 202L);
    }

    @Test
    void rejectsExistingNormalizedEmail() {
        when(users.existsByEmail("customer@example.com")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.register(request()));
        verifyNoInteractions(customers, audit);
    }

    @Test
    void rejectsExistingNormalizedPhone() {
        when(customers.existsByPhone("9000000001")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.register(request()));
        verify(users).existsByEmail("customer@example.com");
        verifyNoInteractions(audit);
    }

    @Test
    void translatesEmailUniquenessConflictAfterPrecheck() {
        when(users.saveAndFlush(any(User.class))).thenThrow(dbFailure(1062, "users.email"));
        assertThrows(DuplicateResourceException.class, () -> service.register(request()));
        verifyNoInteractions(audit);
    }

    @Test
    void translatesPhoneUniquenessConflictAfterPrecheck() {
        stubUserSave();
        when(customers.saveAndFlush(any(Customer.class))).thenThrow(dbFailure(1062, "customers.phone"));
        assertThrows(DuplicateResourceException.class, () -> service.register(request()));
        verifyNoInteractions(audit);
    }

    @Test
    void unrelatedIntegrityFailurePropagatesWithoutCreatingAudit() {
        stubUserSave();
        var failure = dbFailure(1062, "customers.user_id");
        when(customers.saveAndFlush(any(Customer.class))).thenThrow(failure);
        assertSame(failure, assertThrows(DataIntegrityViolationException.class, () -> service.register(request())));
        verifyNoInteractions(audit);
    }

    @Test
    void auditFailurePropagatesToTheTransactionBoundary() {
        stubUserSave();
        when(customers.saveAndFlush(any(Customer.class))).thenAnswer(invocation -> {
            Customer profile = invocation.getArgument(0);
            ReflectionTestUtils.setField(profile, "id", 202L);
            return profile;
        });
        doThrow(new IllegalStateException("Simulated audit failure")).when(audit)
                .recordCustomerRegistration(101L, 202L);
        assertThrows(IllegalStateException.class, () -> service.register(request()));
    }

    private void stubUserSave() {
        when(users.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 101L);
            return user;
        });
    }

    private static DataIntegrityViolationException dbFailure(int code, String key) {
        var sql = new java.sql.SQLException("Simulated database failure", "23000", code);
        return new DataIntegrityViolationException("Simulated integrity failure",
                new ConstraintViolationException("Simulated constraint failure", sql, key));
    }

    private static RegisterRequest request() {
        return new RegisterRequest("Demo", "Customer", " CUSTOMER@EXAMPLE.COM ", "+91-9000000001",
                " sample-only password ", LocalDate.of(2000, 5, 15), "Demo Address", null, null);
    }
}
