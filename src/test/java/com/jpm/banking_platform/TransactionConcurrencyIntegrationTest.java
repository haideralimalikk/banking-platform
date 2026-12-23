
package com.jpm.banking_platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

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
class TransactionConcurrencyIntegrationTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Test
    void shouldAllowOnlyOneWithdrawalWhenTwoRequestsArriveConcurrently()
            throws Exception {

        // Arrange: create a customer
        Customer customer = new Customer(
                "Concurrency",
                "Test",
                "concurrency-" + System.nanoTime() + "@test.com"
        );

        customer = customerRepository.save(customer);

        // Arrange: create an account with £100
        Account account = new Account(
                "CONC" + System.nanoTime(),
                AccountType.CURRENT,
                "GBP",
                customer
        );

        account.setBalance(new BigDecimal("100.00"));

        Account savedAccount = accountRepository.saveAndFlush(account);

        String accountNumber = savedAccount.getAccountNumber();
        Long accountId = savedAccount.getId();

        // Arrange: prepare two threads
        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {

            // Each thread waits until both are ready
            // before attempting the withdrawal.
            Callable<Boolean> withdrawalTask = () -> {
                ready.countDown();

                start.await();

                try {
                    transactionService.withdraw(
                            accountNumber,
                            new BigDecimal("80.00")
                    );

                    return true;

                } catch (IllegalArgumentException exception) {
                    return false;
                }
            };

            Future<Boolean> firstRequest =
                    executor.submit(withdrawalTask);

            Future<Boolean> secondRequest =
                    executor.submit(withdrawalTask);

            // Wait until both threads are ready.
            assertTrue(ready.await(5, TimeUnit.SECONDS));

            // Release both requests at approximately the same time.
            start.countDown();

            boolean firstSucceeded =
                    firstRequest.get(10, TimeUnit.SECONDS);

            boolean secondSucceeded =
                    secondRequest.get(10, TimeUnit.SECONDS);

            // Assert: exactly one withdrawal succeeded.
            assertNotEquals(firstSucceeded, secondSucceeded);

            int successfulWithdrawals =
                    (firstSucceeded ? 1 : 0)
                    + (secondSucceeded ? 1 : 0);

            assertEquals(1, successfulWithdrawals);

        } finally {
            executor.shutdownNow();
        }

        // Assert: the final database balance is £20.
        Account accountAfterWithdrawals =
                accountRepository.findById(accountId).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("20.00").compareTo(
                        accountAfterWithdrawals.getBalance()
                )
        );

        // Assert: only one withdrawal transaction was saved.
        List<Transaction> transactions =
                transactionRepository.findByAccountId(accountId);

        assertEquals(1, transactions.size());
    }
}
