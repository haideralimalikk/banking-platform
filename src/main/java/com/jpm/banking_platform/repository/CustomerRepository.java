package com.jpm.banking_platform.repository;

import com.jpm.banking_platform.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
boolean existsByEmail(String email);
}