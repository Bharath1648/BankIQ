package com.bankiq.customer.repository;

import java.util.Optional;

import com.bankiq.customer.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByUser_Id(Long userId);

    boolean existsByPhone(String normalizedPhone);
}
