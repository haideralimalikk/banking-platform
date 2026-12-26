package com.jpm.banking_platform;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.jpm.banking_platform.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.entity.OutboxEvent;
import com.jpm.banking_platform.entity.OutboxStatus;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.event.TransactionEvent;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.repository.OutboxEventRepository;
import com.jpm.banking_platform.service.TransactionService;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test",
    "outbox.publisher.enabled=false"
})
class OutboxIntegrationTest {

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Account createAccount() {

        Customer customer = customerRepository.save(
                new Customer(
                        "Test",
                        "Customer",
                        UUID.randomUUID() + "@example.test"));

        return accountRepository.save(
                new Account(
                        UUID.randomUUID().toString()
                                .replace("-", "")
                                .substring(0, 16),
                        AccountType.CURRENT,
                        "GBP",
                        customer));
    }

    @Test
    void shouldPersistOutboxEventForSuccessfulDeposit() {

        Account account = createAccount();

        Transaction transaction = transactionService.deposit(
                account.getAccountNumber(),
                new BigDecimal("500.00"));

        OutboxEvent outboxEvent = outboxEventRepository.findAll()
                .stream()
                .filter(event -> event.getAggregateId()
                        .equals(account.getAccountNumber()))
                .findFirst()
                .orElseThrow();

        assertEquals(OutboxStatus.PENDING, outboxEvent.getStatus());
        assertEquals("TRANSACTION_COMPLETED", outboxEvent.getEventType());
        assertEquals(0, outboxEvent.getRetryCount());
        assertNull(outboxEvent.getPublishedAt());

        TransactionEvent event = objectMapper.readValue(
                outboxEvent.getPayload(),
                TransactionEvent.class);

        assertEquals(outboxEvent.getEventId(), event.eventId());
        assertEquals(transaction.getReference(),
                event.transactionReference());
        assertEquals(account.getAccountNumber(), event.accountNumber());
        assertEquals("DEPOSIT", event.type());
        assertEquals("GBP", event.currencyCode());

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(event.amount()));
    }

    @Test
    void shouldRollbackFinancialTransactionAndOutboxTogether() {

        Account account = createAccount();

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {

            transactionService.deposit(
                    account.getAccountNumber(),
                    new BigDecimal("500.00"));

            assertEquals(
                    1,
                    transactionRepository
                            .findByAccountId(account.getId())
                            .size());

            assertEquals(
                    1L,
                    outboxEventRepository.findAll()
                            .stream()
                            .filter(event -> event.getAggregateId()
                                    .equals(account.getAccountNumber()))
                            .count());

            status.setRollbackOnly();
        });

        Account updatedAccount = accountRepository
                .findById(account.getId())
                .orElseThrow();

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(updatedAccount.getBalance()));

        assertTrue(
                transactionRepository
                        .findByAccountId(account.getId())
                        .isEmpty());

        assertFalse(
                outboxEventRepository.findAll()
                        .stream()
                        .anyMatch(event -> event.getAggregateId()
                                .equals(account.getAccountNumber())));
    }
}