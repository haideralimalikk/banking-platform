package com.jpm.banking_platform;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.service.OutboxService;
import com.jpm.banking_platform.service.TransactionService;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test",
    "outbox.publisher.enabled=false"
})
class OutboxRollbackIntegrationTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @MockitoBean
    private OutboxService outboxService;

    @Test
    void shouldRollbackDepositWhenOutboxCreationFails() {

        Customer customer = customerRepository.save(
                new Customer(
                        "Test",
                        "Customer",
                        UUID.randomUUID() + "@example.test"
                )
        );

        Account account = accountRepository.save(
                new Account(
                        UUID.randomUUID().toString()
                                .replace("-", "")
                                .substring(0, 16),
                        AccountType.CURRENT,
                        "GBP",
                        customer
                )
        );

        doThrow(new RuntimeException("Simulated outbox failure"))
                .when(outboxService)
                .createTransactionEvent(any(Transaction.class));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> transactionService.deposit(
                        account.getAccountNumber(),
                        new BigDecimal("500.00")
                )
        );

        assertEquals(
                "Simulated outbox failure",
                exception.getMessage()
        );

        Account updatedAccount = accountRepository
                .findById(account.getId())
                .orElseThrow();

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(updatedAccount.getBalance())
        );

        assertTrue(
                transactionRepository
                        .findByAccountId(account.getId())
                        .isEmpty()
        );

        verify(outboxService, times(1))
                .createTransactionEvent(any(Transaction.class));
    }
}