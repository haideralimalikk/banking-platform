package com.jpm.banking_platform;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.repository.IdempotencyRecordRepository;
import com.jpm.banking_platform.service.TransactionService;
import com.jpm.banking_platform.exception.FraudDetectedException;
import com.jpm.banking_platform.fraud.FraudReason;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test"
})
class FraudIntegrationTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    private Account createAccount(BigDecimal balance) {

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        Customer customer = new Customer(
                "Fraud",
                "Integration",
                uniqueId + "@test.com"
        );

        customer = customerRepository.save(customer);

        Account account = new Account(
                uniqueId.substring(0, 16),
                AccountType.CURRENT,
                "GBP",
                customer
        );

        account.setBalance(balance);

        return accountRepository.saveAndFlush(account);
    }

    @Test
    void shouldAllowNormalTransfer() {

        // Arrange
        Account source = createAccount(new BigDecimal("5000"));
        Account destination = createAccount(new BigDecimal("1000"));

        String idempotencyKey = UUID.randomUUID().toString();

        // Act
        var transactions = transactionService.transfer(
                source.getAccountNumber(),
                destination.getAccountNumber(),
                new BigDecimal("500"),
                idempotencyKey
        );

        // Assert: reload committed balances
        Account updatedSource = accountRepository
                .findById(source.getId()).orElseThrow();

        Account updatedDestination = accountRepository
                .findById(destination.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("4500")
                        .compareTo(updatedSource.getBalance())
        );

        assertEquals(
                0,
                new BigDecimal("1500")
                        .compareTo(updatedDestination.getBalance())
        );

        assertEquals(2, transactions.size());

        assertEquals(
                1,
                transactionRepository.findByAccountId(source.getId()).size()
        );

        assertEquals(
                1,
                transactionRepository.findByAccountId(destination.getId()).size()
        );

        assertTrue(
                idempotencyRecordRepository
                        .findByIdempotencyKey(idempotencyKey)
                        .isPresent()
        );
    }

    @Test
    void shouldRejectLargeTransactionAndRollback() {

        // Arrange
        Account source = createAccount(new BigDecimal("15000"));
        Account destination = createAccount(new BigDecimal("2000"));

        String idempotencyKey = UUID.randomUUID().toString();

        // Act
        FraudDetectedException exception = assertThrows(
                FraudDetectedException.class,
                () -> transactionService.transfer(
                        source.getAccountNumber(),
                        destination.getAccountNumber(),
                        new BigDecimal("10000"),
                        idempotencyKey
                )
        );

        // Assert: correct fraud reason
        assertTrue(
                exception.getReasons()
                        .contains(FraudReason.LARGE_TRANSACTION)
        );

        // Reload accounts from database
        Account updatedSource = accountRepository
                .findById(source.getId()).orElseThrow();

        Account updatedDestination = accountRepository
                .findById(destination.getId()).orElseThrow();

        // Assert: balances unchanged
        assertEquals(
                0,
                new BigDecimal("15000")
                        .compareTo(updatedSource.getBalance())
        );

        assertEquals(
                0,
                new BigDecimal("2000")
                        .compareTo(updatedDestination.getBalance())
        );

        // Assert: no transaction records created
        assertTrue(
                transactionRepository
                        .findByAccountId(source.getId()).isEmpty()
        );

        assertTrue(
                transactionRepository
                        .findByAccountId(destination.getId()).isEmpty()
        );

        // Assert: idempotency reservation rolled back
        assertTrue(
                idempotencyRecordRepository
                        .findByIdempotencyKey(idempotencyKey).isEmpty()
        );
    }

    @Test
    void shouldRejectHighFrequencyTransfer() {

        // Arrange
        Account source = createAccount(new BigDecimal("5000"));
        Account destination = createAccount(new BigDecimal("1000"));

        BigDecimal amount = new BigDecimal("100");

        // Execute four successful transfers
        for (int i = 0; i < 4; i++) {

            transactionService.transfer(
                    source.getAccountNumber(),
                    destination.getAccountNumber(),
                    amount,
                    UUID.randomUUID().toString()
            );
        }

        String rejectedKey = UUID.randomUUID().toString();

        // Attempt fifth transfer
        FraudDetectedException exception = assertThrows(
                FraudDetectedException.class,
                () -> transactionService.transfer(
                        source.getAccountNumber(),
                        destination.getAccountNumber(),
                        amount,
                        rejectedKey
                )
        );

        // Verify fraud reason
        assertTrue(
                exception.getReasons()
                        .contains(FraudReason.HIGH_TRANSACTION_FREQUENCY)
        );

        // Reload account balances
        Account updatedSource = accountRepository
                .findById(source.getId()).orElseThrow();

        Account updatedDestination = accountRepository
                .findById(destination.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("4600")
                        .compareTo(updatedSource.getBalance())
        );

        assertEquals(
                0,
                new BigDecimal("1400")
                        .compareTo(updatedDestination.getBalance())
        );

        // Only four successful outgoing transactions
        assertEquals(
                4,
                transactionRepository.findByAccountId(source.getId()).size()
        );

        assertEquals(
                4,
                transactionRepository.findByAccountId(destination.getId()).size()
        );

        // Rejected reservation must be rolled back
        assertTrue(
                idempotencyRecordRepository
                        .findByIdempotencyKey(rejectedKey).isEmpty()
        );
    }

    @Test
    void shouldRejectTransferExceedingDailyLimit() {

        // Arrange
        Account source = createAccount(new BigDecimal("30000"));
        Account destination = createAccount(new BigDecimal("1000"));

        // Execute three successful transfers
        for (int i = 0; i < 3; i++) {

            transactionService.transfer(
                    source.getAccountNumber(),
                    destination.getAccountNumber(),
                    new BigDecimal("6000"),
                    UUID.randomUUID().toString()
            );
        }

        // Daily total reaches exactly £20,000
        transactionService.transfer(
                source.getAccountNumber(),
                destination.getAccountNumber(),
                new BigDecimal("2000"),
                UUID.randomUUID().toString()
        );

        String rejectedKey = UUID.randomUUID().toString();

        // Attempt to exceed the daily limit
        FraudDetectedException exception = assertThrows(
                FraudDetectedException.class,
                () -> transactionService.transfer(
                        source.getAccountNumber(),
                        destination.getAccountNumber(),
                        new BigDecimal("100"),
                        rejectedKey
                )
        );

        // Verify daily limit fraud reason
        assertTrue(
                exception.getReasons()
                        .contains(FraudReason.DAILY_LIMIT_EXCEEDED)
        );

        // Reload balances
        Account updatedSource = accountRepository
                .findById(source.getId()).orElseThrow();

        Account updatedDestination = accountRepository
                .findById(destination.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("10000")
                        .compareTo(updatedSource.getBalance())
        );

        assertEquals(
                0,
                new BigDecimal("21000")
                        .compareTo(updatedDestination.getBalance())
        );

        // Verify only four successful transfers
        assertEquals(
                4,
                transactionRepository.findByAccountId(source.getId()).size()
        );

        assertEquals(
                4,
                transactionRepository.findByAccountId(destination.getId()).size()
        );

        // Verify idempotency reservation rollback
        assertTrue(
                idempotencyRecordRepository
                        .findByIdempotencyKey(rejectedKey).isEmpty()
        );
    }

    @Test
    void shouldEnforceDailyLimitUnderConcurrentTransfers()
            throws Exception {

        // Arrange
        Account source = createAccount(new BigDecimal("40000"));
        Account destination = createAccount(new BigDecimal("1000"));

        // Establish £10,000 of existing daily transfers
        for (int i = 0; i < 2; i++) {
            transactionService.transfer(
                    source.getAccountNumber(),
                    destination.getAccountNumber(),
                    new BigDecimal("5000"),
                    UUID.randomUUID().toString()
            );
        }

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        Callable<Boolean> transferTask = () -> {

            readyLatch.countDown();

            if (!startLatch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Start timeout");
            }

            try {
                transactionService.transfer(
                        source.getAccountNumber(),
                        destination.getAccountNumber(),
                        new BigDecimal("6000"),
                        UUID.randomUUID().toString()
                );

                return true;

            } catch (FraudDetectedException exception) {

                assertTrue(
                        exception.getReasons()
                                .contains(FraudReason.DAILY_LIMIT_EXCEEDED)
                );

                return false;
            }
        };

        try {

            // Submit both tasks
            Future<Boolean> firstResult = executor.submit(transferTask);
            Future<Boolean> secondResult = executor.submit(transferTask);

            // Wait until both workers are ready
            assertTrue(readyLatch.await(10, TimeUnit.SECONDS));

            // Release both workers
            startLatch.countDown();

            boolean firstSuccessful =
                    firstResult.get(20, TimeUnit.SECONDS);

            boolean secondSuccessful =
                    secondResult.get(20, TimeUnit.SECONDS);

            // Exactly one transfer must succeed
            assertNotEquals(firstSuccessful, secondSuccessful);

        } finally {
            executor.shutdownNow();
        }

        // Reload committed account balances
        Account updatedSource = accountRepository
                .findById(source.getId()).orElseThrow();

        Account updatedDestination = accountRepository
                .findById(destination.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("24000")
                        .compareTo(updatedSource.getBalance())
        );

        assertEquals(
                0,
                new BigDecimal("17000")
                        .compareTo(updatedDestination.getBalance())
        );

        // Two initial transfers and one concurrent transfer
        assertEquals(
                3,
                transactionRepository.findByAccountId(source.getId()).size()
        );

        assertEquals(
                3,
                transactionRepository.findByAccountId(destination.getId()).size()
        );
    }

    @Test
    void shouldReplaySuccessfulTransferWithoutReevaluatingFraud() {

        Account source = createAccount(new BigDecimal("40000"));
        Account destination = createAccount(new BigDecimal("1000"));

        BigDecimal amount = new BigDecimal("6000");
        String idempotencyKey = UUID.randomUUID().toString();

        // Original successful transfer
        var originalTransactions = transactionService.transfer(
                source.getAccountNumber(),
                destination.getAccountNumber(),
                amount,
                idempotencyKey
        );

        // Increase daily outgoing total to £18,000
        for (int i = 0; i < 2; i++) {
            transactionService.transfer(
                    source.getAccountNumber(),
                    destination.getAccountNumber(),
                    amount,
                    UUID.randomUUID().toString()
            );
        }

        // Replay the original request
        var replayedTransactions = transactionService.transfer(
                source.getAccountNumber(),
                destination.getAccountNumber(),
                amount,
                idempotencyKey
        );

        // Verify original transaction IDs are returned
        assertEquals(
                originalTransactions.get(0).getId(),
                replayedTransactions.get(0).getId()
        );

        assertEquals(
                originalTransactions.get(1).getId(),
                replayedTransactions.get(1).getId()
        );

        // Verify no additional money was transferred
        Account updatedSource = accountRepository
                .findById(source.getId()).orElseThrow();

        Account updatedDestination = accountRepository
                .findById(destination.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("22000")
                        .compareTo(updatedSource.getBalance())
        );

        assertEquals(
                0,
                new BigDecimal("19000")
                        .compareTo(updatedDestination.getBalance())
        );

        assertEquals(
                3,
                transactionRepository.findByAccountId(source.getId()).size()
        );

        assertEquals(
                3,
                transactionRepository.findByAccountId(destination.getId()).size()
        );
    }
}