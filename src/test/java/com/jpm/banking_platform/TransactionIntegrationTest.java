
package com.jpm.banking_platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

import java.time.LocalDateTime;

import com.jpm.banking_platform.entity.TransactionType;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jakarta.persistence.EntityManager;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.service.TransactionService;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test"
})
class TransactionIntegrationTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private TransactionRepository transactionRepository;

    @Test
    void shouldRollbackDepositWhenTransactionSaveFails() {

        Customer customer = new Customer(
                "Integration",
                "Test",
                "integration-" + System.nanoTime() + "@test.com"
        );

        customer = customerRepository.save(customer);

        Account account = new Account(
                "TEST" + System.nanoTime(),
                AccountType.CURRENT,
                "GBP",
                customer
        );

        account.setBalance(new BigDecimal("100.00"));

        Account savedAccount = accountRepository.saveAndFlush(account);

        Long accountId = savedAccount.getId();
        String accountNumber = savedAccount.getAccountNumber();

        when(transactionRepository.save(any(Transaction.class)))
                .thenThrow(new RuntimeException("Simulated database failure"));

        assertThrows(RuntimeException.class, () ->
                transactionService.deposit(
                        accountNumber,
                        new BigDecimal("50.00")
                )
        );

        entityManager.clear();

        Account accountAfterFailure =
                accountRepository.findById(accountId).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("100.00").compareTo(
                        accountAfterFailure.getBalance()
                )
        );
    }

    @Test
    void shouldRollbackEntireTransferWhenSecondTransactionSaveFails() {

        // Arrange: create a customer
        Customer customer = new Customer(
                "Transfer",
                "Integration",
                "transfer-" + System.nanoTime() + "@test.com"
        );

        customer = customerRepository.save(customer);

        // Arrange: create source account with £500
        Account sourceAccount = new Account(
                "SRC" + System.nanoTime(),
                AccountType.CURRENT,
                "GBP",
                customer
        );

        sourceAccount.setBalance(new BigDecimal("500.00"));

        sourceAccount = accountRepository.saveAndFlush(sourceAccount);

        // Arrange: create destination account with £200
        Account destinationAccount = new Account(
                "DST" + System.nanoTime(),
                AccountType.CURRENT,
                "GBP",
                customer
        );

        destinationAccount.setBalance(new BigDecimal("200.00"));

        destinationAccount = accountRepository.saveAndFlush(destinationAccount);

        Long sourceAccountId = sourceAccount.getId();
        Long destinationAccountId = destinationAccount.getId();

        String sourceAccountNumber = sourceAccount.getAccountNumber();
        String destinationAccountNumber = destinationAccount.getAccountNumber();

        when(transactionRepository
        .countByAccount_AccountNumberAndTypeAndTimestampGreaterThanEqual(
                anyString(),
                any(TransactionType.class),
                any(LocalDateTime.class)
        )).thenReturn(0L);

        when(transactionRepository.sumTransactionAmounts(
                anyString(),
                any(TransactionType.class),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(BigDecimal.ZERO);
        // Arrange: allow first transaction save but fail the second
        AtomicInteger saveCounter = new AtomicInteger(0);

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> {

                    if (saveCounter.incrementAndGet() == 2) {
                        throw new RuntimeException(
                                "Simulated second transaction save failure"
                        );
                    }

                    return invocation.getArgument(0);
                });

        // Act and Assert: transfer must fail
       RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> transactionService.transfer(
                        sourceAccountNumber,
                        destinationAccountNumber,
                        new BigDecimal("100.00"),
                        "integration-transfer-001"
                )
        );

        assertEquals(
                "Simulated second transaction save failure",
                exception.getMessage()
        );

        // Clear JPA's first-level cache
        entityManager.clear();

        // Assert: source balance must remain £500
        Account sourceAfterFailure =
                accountRepository.findById(sourceAccountId).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(
                        sourceAfterFailure.getBalance()
                )
        );

        // Assert: destination balance must remain £200
        Account destinationAfterFailure =
                accountRepository.findById(destinationAccountId).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("200.00").compareTo(
                        destinationAfterFailure.getBalance()
                )
        );

        // Assert: both transaction save attempts happened
        assertEquals(2, saveCounter.get());
    }

    
}
