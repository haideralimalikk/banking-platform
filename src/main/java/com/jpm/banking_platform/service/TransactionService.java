
package com.jpm.banking_platform.service;

import java.math.BigDecimal;
import java.util.List;

import com.jpm.banking_platform.entity.Transaction;

public interface TransactionService {

    Transaction deposit(String accountNumber, BigDecimal amount);

    Transaction withdraw(String accountNumber, BigDecimal amount);

    List<Transaction> getTransactionsByAccountNumber(String accountNumber);

    List<Transaction> transfer(
            String sourceAccountNumber,
            String destinationAccountNumber,
            BigDecimal amount,
            String idempotencyKey
    );
}
