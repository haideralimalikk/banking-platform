
package com.jpm.banking_platform.controller;

import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.exception.AccountNotFoundException;
import com.jpm.banking_platform.exception.GlobalExceptionHandler;
import com.jpm.banking_platform.service.TransactionService;

@WebMvcTest(TransactionController.class)
@Import(GlobalExceptionHandler.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    private final String accountNumber = "TEST123456789012";

    private Transaction createTransaction(
            TransactionType type,
            BigDecimal amount) {

        Account account = new Account(
                accountNumber,
                AccountType.CURRENT,
                "GBP",
                null
        );

        return new Transaction(
                "TEST-REFERENCE-123",
                account,
                type,
                amount,
                "GBP",
                type == TransactionType.DEPOSIT
                        ? "Money deposited"
                        : "Money withdrawn"
        );
    }

    @Test
    void shouldDepositMoneySuccessfully() throws Exception {

        Transaction transaction = createTransaction(
                TransactionType.DEPOSIT,
                new BigDecimal("100.00")
        );

        when(transactionService.deposit(
                accountNumber,
                new BigDecimal("100.00")
        )).thenReturn(transaction);

        mockMvc.perform(post(
                "/api/accounts/{accountNumber}/transactions/deposit",
                accountNumber)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "amount": 100.00
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("DEPOSIT"))
                .andExpect(jsonPath("$.amount").value(100.00))
                .andExpect(jsonPath("$.currencyCode").value("GBP"));
    }

    @Test
    void shouldWithdrawMoneySuccessfully() throws Exception {

        Transaction transaction = createTransaction(
                TransactionType.WITHDRAWAL,
                new BigDecimal("30.00")
        );

        when(transactionService.withdraw(
                accountNumber,
                new BigDecimal("30.00")
        )).thenReturn(transaction);

        mockMvc.perform(post(
                "/api/accounts/{accountNumber}/transactions/withdraw",
                accountNumber)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "amount": 30.00
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.amount").value(30.00))
                .andExpect(jsonPath("$.currencyCode").value("GBP"));
    }

    @Test
    void shouldRejectZeroAmount() throws Exception {

        mockMvc.perform(post(
                "/api/accounts/{accountNumber}/transactions/deposit",
                accountNumber)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "amount": 0
                        }
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNegativeAmount() throws Exception {

        mockMvc.perform(post(
                "/api/accounts/{accountNumber}/transactions/withdraw",
                accountNumber)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "amount": -50
                        }
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMissingAmount() throws Exception {

        mockMvc.perform(post(
                "/api/accounts/{accountNumber}/transactions/deposit",
                accountNumber)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnTransactionHistorySuccessfully() throws Exception {

        Transaction deposit = createTransaction(
                TransactionType.DEPOSIT,
                new BigDecimal("100.00")
        );

        Transaction withdrawal = createTransaction(
                TransactionType.WITHDRAWAL,
                new BigDecimal("30.00")
        );

        when(transactionService.getTransactionsByAccountNumber(accountNumber))
                .thenReturn(List.of(deposit, withdrawal));

        mockMvc.perform(get(
                "/api/accounts/{accountNumber}/transactions",
                accountNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("DEPOSIT"))
                .andExpect(jsonPath("$[0].amount").value(100.00))
                .andExpect(jsonPath("$[1].type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$[1].amount").value(30.00));
    }

    @Test
    void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {

        when(transactionService.deposit(
                accountNumber,
                new BigDecimal("100.00")
        )).thenThrow(new AccountNotFoundException(accountNumber));

        mockMvc.perform(post(
                "/api/accounts/{accountNumber}/transactions/deposit",
                accountNumber)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "amount": 100.00
                        }
                        """))
                .andExpect(status().isNotFound());
    }
}
