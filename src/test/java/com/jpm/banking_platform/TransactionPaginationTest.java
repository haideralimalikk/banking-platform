package com.jpm.banking_platform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.service.TransactionService;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test"
})
@AutoConfigureMockMvc
@Transactional
class TransactionPaginationTest {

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

        Customer customer = customerRepository.save(
                new Customer(
                        "Test",
                        "Customer",
                        uniqueId + "@example.com"));

        return accountRepository.saveAndFlush(
                new Account(
                        uniqueId.substring(0, 16),
                        AccountType.CURRENT,
                        "GBP",
                        customer));
    }

    @Test
    void shouldReturnFirstPageWithCorrectMetadata() throws Exception {

        Account account = createAccount();
        String accountNumber = account.getAccountNumber();

        transactionService.deposit(accountNumber, new BigDecimal("100"));
        transactionService.deposit(accountNumber, new BigDecimal("200"));
        transactionService.deposit(accountNumber, new BigDecimal("300"));

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                accountNumber)
                .param("page", "0")
                .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));
    }

    @Test
    void shouldReturnRemainingTransactionsOnSecondPage() throws Exception {

        Account account = createAccount();
        String accountNumber = account.getAccountNumber();

        transactionService.deposit(accountNumber, new BigDecimal("100"));
        transactionService.deposit(accountNumber, new BigDecimal("200"));
        transactionService.deposit(accountNumber, new BigDecimal("300"));

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                accountNumber)
                .param("page", "1")
                .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].amount").value(100))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void shouldReturnTransactionsInDescendingOrder() throws Exception {

        Account account = createAccount();
        String accountNumber = account.getAccountNumber();

        transactionService.deposit(accountNumber, new BigDecimal("100"));
        transactionService.deposit(accountNumber, new BigDecimal("200"));
        transactionService.deposit(accountNumber, new BigDecimal("300"));

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                accountNumber)
                .param("page", "0")
                .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].amount").value(300))
                .andExpect(jsonPath("$.content[1].amount").value(200))
                .andExpect(jsonPath("$.content[2].amount").value(100));
    }

    @Test
    void shouldRejectInvalidPageSize() throws Exception {

        Account account = createAccount();

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                account.getAccountNumber())
                .param("page", "0")
                .param("size", "101"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                account.getAccountNumber())
                .param("page", "0")
                .param("size", "0"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                account.getAccountNumber())
                .param("page", "0")
                .param("size", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNegativePageNumber()  throws Exception {

        Account account = createAccount();

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                account.getAccountNumber())
                .param("page", "-1")
                .param("size", "20"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundForNonexistentAccount() throws Exception {

        String accountNumber = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 16);

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                accountNumber)
                .param("page", "0")
                .param("size", "20"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturnEmptyPageForAccountWithoutTransactions() throws Exception {

        Account account = createAccount();

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions/paginated",
                account.getAccountNumber())
                .param("page", "0")
                .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }
}