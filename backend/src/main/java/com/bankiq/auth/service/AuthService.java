package com.bankiq.auth.service;

import com.bankiq.audit.service.AuditService;
import com.bankiq.auth.dto.RegisterRequest;
import com.bankiq.auth.dto.RegisterResponse;
import com.bankiq.common.exception.DuplicateResourceException;
import com.bankiq.customer.entity.Customer;
import com.bankiq.customer.repository.CustomerRepository;
import com.bankiq.user.entity.User;
import com.bankiq.user.enums.Role;
import com.bankiq.user.enums.UserStatus;
import com.bankiq.user.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class AuthService {

    private final UserRepository users;
    private final CustomerRepository customers;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public AuthService(UserRepository users, CustomerRepository customers, PasswordEncoder passwordEncoder,
            AuditService audit) {
        this.users = users;
        this.customers = customers;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional
    public RegisterResponse register(@NotNull @Valid RegisterRequest request) {
        if (users.existsByEmail(request.email())) {
            throw new DuplicateResourceException();
        }
        if (customers.existsByPhone(request.phone())) {
            throw new DuplicateResourceException();
        }

        String hash = passwordEncoder.encode(request.password());
        User user = saveUser(new User(request.email(), hash, Role.CUSTOMER, UserStatus.ACTIVE));
        Customer customer = saveCustomer(new Customer(user, request.firstName(), request.lastName(), request.phone(),
                request.dateOfBirth(), request.address(), request.occupation(), request.monthlyIncome()));
        audit.recordCustomerRegistration(user.getId(), customer.getId());

        return new RegisterResponse("Customer registered successfully", user.getId(), user.getEmail(), user.getRole());
    }

    private User saveUser(User user) {
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException failure) {
            throw classifyDuplicate(failure, "users", "email");
        }
    }

    private Customer saveCustomer(Customer customer) {
        try {
            return customers.saveAndFlush(customer);
        } catch (DataIntegrityViolationException failure) {
            throw classifyDuplicate(failure, "customers", "phone");
        }
    }

    // MySQL reports duplicate keys as error 1062. V1 names the inline unique indexes after their columns.
    private static RuntimeException classifyDuplicate(DataIntegrityViolationException failure, String table, String key) {
        for (Throwable cause = failure.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation && violation.getErrorCode() == 1062) {
                String constraint = violation.getConstraintName();
                if (key.equals(constraint) || (table + "." + key).equals(constraint)) {
                    return new DuplicateResourceException();
                }
                break;
            }
        }
        return failure;
    }
}
