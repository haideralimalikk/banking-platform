package com.jpm.banking_platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.repository.TransactionRepository;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mariadb://localhost:3306/banking_platform_test"
})
@AutoConfigureMockMvc
class TransferControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    private Customer testCustomer;

    private Account sourceAccount;

    private Account destinationAccount;

    private final List<Account> testAccounts = new ArrayList<>();

    @BeforeEach
    void setUp() {

        testAccounts.clear();

        testCustomer = new Customer(
                "Transfer",
                "API Integration",
                "transfer-api-" + UUID.randomUUID() + "@test.com"
        );

        testCustomer = customerRepository.saveAndFlush(testCustomer);

        sourceAccount = new Account(
                UUID.randomUUID().toString().replace("-", "").substring(0, 16),
                AccountType.CURRENT,
                "GBP",
                testCustomer
        );

        sourceAccount.setBalance(new BigDecimal("1000.00"));

        sourceAccount = accountRepository.saveAndFlush(sourceAccount);
        testAccounts.add(sourceAccount);

        destinationAccount = new Account(
                UUID.randomUUID().toString().replace("-", "").substring(0, 16),
                AccountType.CURRENT,
                "GBP",
                testCustomer
        );

        destinationAccount.setBalance(new BigDecimal("200.00"));

        destinationAccount = accountRepository.saveAndFlush(destinationAccount);
        testAccounts.add(destinationAccount);
    }

    @AfterEach
    void cleanUp() {

        for (Account account : testAccounts) {

            transactionRepository.deleteAll(
                    transactionRepository.findByAccountId(account.getId())
            );
        }

        accountRepository.deleteAll(testAccounts);

        if (testCustomer != null) {
            customerRepository.delete(testCustomer);
        }
    }

    @Test
    void successfulTransferShouldUpdateBalancesAndCreateTwoTransactions()
            throws Exception {

        String json = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 100.00
                }
                """.formatted(
                        sourceAccount.getAccountNumber(),
                        destinationAccount.getAccountNumber()
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$[1].type").value("DEPOSIT"));

        Account sourceAfterTransfer =
                accountRepository.findById(sourceAccount.getId()).orElseThrow();

        Account destinationAfterTransfer =
                accountRepository.findById(destinationAccount.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("900.00").compareTo(
                        sourceAfterTransfer.getBalance()
                )
        );

        assertEquals(
                0,
                new BigDecimal("300.00").compareTo(
                        destinationAfterTransfer.getBalance()
                )
        );

        assertEquals(
                1,
                transactionRepository.findByAccountId(sourceAccount.getId()).size()
        );

        assertEquals(
                1,
                transactionRepository.findByAccountId(destinationAccount.getId()).size()
        );
    }

    @Test
    void insufficientBalanceShouldReturn400AndNotChangeBalances()
            throws Exception {

        String json = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 2000.00
                }
                """.formatted(
                        sourceAccount.getAccountNumber(),
                        destinationAccount.getAccountNumber()
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Insufficient account balance"));

        Account sourceAfterFailure =
                accountRepository.findById(sourceAccount.getId()).orElseThrow();

        Account destinationAfterFailure =
                accountRepository.findById(destinationAccount.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("1000.00").compareTo(
                        sourceAfterFailure.getBalance()
                )
        );

        assertEquals(
                0,
                new BigDecimal("200.00").compareTo(
                        destinationAfterFailure.getBalance()
                )
        );

        assertEquals(
                0,
                transactionRepository.findByAccountId(sourceAccount.getId()).size()
        );

        assertEquals(
                0,
                transactionRepository.findByAccountId(destinationAccount.getId()).size()
        );
    }

    @Test
    void transferToSameAccountShouldReturn400() throws Exception {

        String json = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 100.00
                }
                """.formatted(
                        sourceAccount.getAccountNumber(),
                        sourceAccount.getAccountNumber()
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        Account sourceAfterFailure =
                accountRepository.findById(sourceAccount.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("1000.00").compareTo(
                        sourceAfterFailure.getBalance()
                )
        );

        assertEquals(
                0,
                transactionRepository.findByAccountId(sourceAccount.getId()).size()
        );
    }

    @Test
    void transferBetweenDifferentCurrenciesShouldReturn400()
            throws Exception {

        Account usdAccount = new Account(
                UUID.randomUUID().toString().replace("-", "").substring(0, 16),
                AccountType.CURRENT,
                "USD",
                testCustomer
        );

        usdAccount.setBalance(new BigDecimal("500.00"));

        usdAccount = accountRepository.saveAndFlush(usdAccount);
        testAccounts.add(usdAccount);

        String json = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 100.00
                }
                """.formatted(
                        sourceAccount.getAccountNumber(),
                        usdAccount.getAccountNumber()
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        Account sourceAfterFailure =
                accountRepository.findById(sourceAccount.getId()).orElseThrow();

        Account usdAfterFailure =
                accountRepository.findById(usdAccount.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("1000.00").compareTo(
                        sourceAfterFailure.getBalance()
                )
        );

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(
                        usdAfterFailure.getBalance()
                )
        );
    }

    @Test
    void missingSourceAccountShouldReturn404() throws Exception {

        String missingAccountNumber = "9999999999999999";

        String json = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 100.00
                }
                """.formatted(
                        missingAccountNumber,
                        destinationAccount.getAccountNumber()
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    void missingDestinationAccountShouldReturn404() throws Exception {

        String missingAccountNumber = "8888888888888888";

        String json = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 100.00
                }
                """.formatted(
                        sourceAccount.getAccountNumber(),
                        missingAccountNumber
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }


        @Test
        void reusingIdempotencyKeyWithDifferentAmountShouldReturn409()
                throws Exception {

        String idempotencyKey = "integration-test-idempotency-409-" + UUID.randomUUID();

        // First transfer: £100
        String firstJson = """
                {
                        "sourceAccountNumber": "%s",
                        "destinationAccountNumber": "%s",
                        "amount": 100.00
                }
                """.formatted(
                        sourceAccount.getAccountNumber(),
                        destinationAccount.getAccountNumber()
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstJson))
                .andExpect(status().isOk());

        // Second transfer: £200, but reusing the same key
        String secondJson = """
                {
                        "sourceAccountNumber": "%s",
                        "destinationAccountNumber": "%s",
                        "amount": 200.00
                }
                """.formatted(
                        sourceAccount.getAccountNumber(),
                        destinationAccount.getAccountNumber()
                );

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Idempotency key has already been used for a different transfer"));

        // Verify only the original £100 transfer happened
        Account sourceAfterTransfer =
                accountRepository.findById(sourceAccount.getId()).orElseThrow();

        Account destinationAfterTransfer =
                accountRepository.findById(destinationAccount.getId()).orElseThrow();

        assertEquals(
                0,
                new BigDecimal("900.00").compareTo(sourceAfterTransfer.getBalance())
        );

        assertEquals(
                0,
                new BigDecimal("300.00").compareTo(destinationAfterTransfer.getBalance())
        );

        assertEquals(
                1,
                transactionRepository.findByAccountId(sourceAccount.getId()).size()
        );

        assertEquals(
                1,
                transactionRepository.findByAccountId(destinationAccount.getId()).size()
        );
        }

}
