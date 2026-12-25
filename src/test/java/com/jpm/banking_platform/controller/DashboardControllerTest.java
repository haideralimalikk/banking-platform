package com.jpm.banking_platform.controller;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.service.TransactionService;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test"
})
@AutoConfigureMockMvc
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private TransactionService transactionService;

    private Account createAccount() {

        String uniqueId = UUID.randomUUID()
                .toString().replace("-", "");

        Customer customer = new Customer(
                "Dashboard",
                "Test",
                uniqueId + "@test.com");

        customer = customerRepository.save(customer);

        Account account = new Account(
                uniqueId.substring(0, 16),
                AccountType.CURRENT,
                "GBP",
                customer);

        return accountRepository.saveAndFlush(account);
    }

    @Test
    void shouldRetrieveDashboardAsynchronously() throws Exception {

        Account account = createAccount();

        String accountNumber = account.getAccountNumber();

        transactionService.deposit(
                accountNumber, new BigDecimal("1000"));

        transactionService.withdraw(
                accountNumber, new BigDecimal("200"));

        MvcResult mvcResult = mockMvc.perform(
                get("/api/accounts/{accountNumber}/dashboard",
                        accountNumber))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(mvcResult))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.accountNumber")
                        .value(accountNumber))
                .andExpect(jsonPath("$.account.balance")
                        .value(800))
                .andExpect(jsonPath("$.analytics.totalDeposits")
                        .value(1000))
                .andExpect(jsonPath("$.analytics.totalWithdrawals")
                        .value(200))
                .andExpect(jsonPath("$.analytics.totalTransactions")
                        .value(2))
                .andExpect(jsonPath("$.analytics.averageTransactionAmount")
                        .value(600));
    }

    @Test
    void shouldReturnNotFoundForInvalidAccount() throws Exception {

        String invalidAccountNumber = UUID.randomUUID()
                .toString().replace("-", "").substring(0, 16);

        MvcResult mvcResult = mockMvc.perform(
                get("/api/accounts/{accountNumber}/dashboard",
                        invalidAccountNumber))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(mvcResult))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists());
    }
}