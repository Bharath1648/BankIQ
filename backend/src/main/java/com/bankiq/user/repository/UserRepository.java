package com.bankiq.user.repository;

import java.util.Optional;

import com.bankiq.user.entity.User;
import com.bankiq.user.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String normalizedEmail);

    boolean existsByEmail(String normalizedEmail);

    boolean existsByRole(Role role);
}
