package com.jpm.banking_platform.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jpm.banking_platform.entity.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByAccountId(Long accountId);
}