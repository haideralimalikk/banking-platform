package com.jpm.banking_platform.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.UUID;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.projection.TransactionAnalyticsProjection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;

import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.service.TransactionService;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test"
})
@AutoConfigureMockMvc
@Transactional
class TransactionAnalyticsControllerTest {

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionService transactionService;

    private Account createTestAccount() {

    Customer customer = new Customer(
            "Test",
            "Customer",
            UUID.randomUUID() + "@test.com"
    );

    customerRepository.save(customer);

    Account account = new Account(
            UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 16),
            AccountType.CURRENT,
            "GBP",
            customer
    );

    return accountRepository.save(account);
}

    @Test
    void shouldReturn404WhenAccountDoesNotExist() throws Exception {

        mockMvc.perform(
                get("/api/accounts/NONEXISTENT-ACCOUNT/analytics")
        )
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturnAnalyticsForExistingAccount() throws Exception {

        Account account = createTestAccount();

        String accountNumber = account.getAccountNumber();

        transactionService.deposit(
                accountNumber, new BigDecimal("1000"));

        transactionService.deposit(
                accountNumber, new BigDecimal("500"));

        transactionService.withdraw(
                accountNumber, new BigDecimal("200"));

        transactionService.withdraw(
                accountNumber, new BigDecimal("300"));

        mockMvc.perform(
                get("/api/accounts/{accountNumber}/analytics",
                        accountNumber)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accountNumber").value(accountNumber))
        .andExpect(jsonPath("$.currencyCode").value("GBP"))
        .andExpect(jsonPath("$.totalDeposits").value(1500))
        .andExpect(jsonPath("$.totalWithdrawals").value(500))
        .andExpect(jsonPath("$.largestDeposit").value(1000))
        .andExpect(jsonPath("$.largestWithdrawal").value(300))
        .andExpect(jsonPath("$.totalTransactions").value(4))
        .andExpect(jsonPath("$.averageTransactionAmount").value(500))
        .andExpect(jsonPath("$.totalsByType.DEPOSIT").value(1500))
        .andExpect(jsonPath("$.totalsByType.WITHDRAWAL").value(500));
    }

    @Test
    void shouldReturnAnalyticsForEmptyAccount() throws Exception {

        Account account = createTestAccount();

        mockMvc.perform(
                get("/api/accounts/{accountNumber}/analytics",
                        account.getAccountNumber())
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accountNumber")
                .value(account.getAccountNumber()))
        .andExpect(jsonPath("$.currencyCode").value("GBP"))
        .andExpect(jsonPath("$.totalDeposits").value(0))
        .andExpect(jsonPath("$.totalWithdrawals").value(0))
        .andExpect(jsonPath("$.largestDeposit").value(0))
        .andExpect(jsonPath("$.largestWithdrawal").value(0))
        .andExpect(jsonPath("$.totalTransactions").value(0))
        .andExpect(jsonPath("$.averageTransactionAmount").value(0))
        .andExpect(jsonPath("$.totalsByType").isEmpty());
    }

    @Test
    void shouldCalculateAnalyticsUsingDatabaseProjection() {

        Account account = createTestAccount();

        String accountNumber = account.getAccountNumber();

        transactionService.deposit(
                accountNumber, new BigDecimal("1000"));

        transactionService.deposit(
                accountNumber, new BigDecimal("500"));

        transactionService.withdraw(
                accountNumber, new BigDecimal("200"));

        transactionService.withdraw(
                accountNumber, new BigDecimal("300"));

        TransactionAnalyticsProjection projection =
                transactionRepository.findAnalyticsByAccountId(
                        account.getId());

        assertEquals(0, new BigDecimal("1500")
                .compareTo(projection.getTotalDeposits()));

        assertEquals(0, new BigDecimal("500")
                .compareTo(projection.getTotalWithdrawals()));

        assertEquals(0, new BigDecimal("1000")
                .compareTo(projection.getLargestDeposit()));

        assertEquals(0, new BigDecimal("300")
                .compareTo(projection.getLargestWithdrawal()));

        assertEquals(4L, projection.getTotalTransactions());

        assertEquals(0, new BigDecimal("500")
                .compareTo(projection.getAverageTransactionAmount()));
    }

    @Test
    void shouldReturnZeroAnalyticsForEmptyDatabaseHistory() {

        Account account = createTestAccount();

        TransactionAnalyticsProjection projection =
                transactionRepository.findAnalyticsByAccountId(
                        account.getId());

        assertEquals(0, BigDecimal.ZERO
                .compareTo(projection.getTotalDeposits()));

        assertEquals(0, BigDecimal.ZERO
                .compareTo(projection.getTotalWithdrawals()));

        assertEquals(0, BigDecimal.ZERO
                .compareTo(projection.getLargestDeposit()));

        assertEquals(0, BigDecimal.ZERO
                .compareTo(projection.getLargestWithdrawal()));

        assertEquals(0L, projection.getTotalTransactions());

        assertEquals(0, BigDecimal.ZERO
                .compareTo(projection.getAverageTransactionAmount()));
    }
}