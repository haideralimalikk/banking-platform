package com.jpm.banking_platform.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.exception.AccountNotFoundException;
import com.jpm.banking_platform.exception.CustomerNotFoundException;
import com.jpm.banking_platform.service.AccountService;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @Test
    void shouldCreateAccountSuccessfully() throws Exception {

        Customer customer = new Customer(
                "Haider",
                "Ali",
                "haider@example.com"
        );

        Account account = new Account(
                "1234567890123456",
                AccountType.CURRENT,
                "GBP",
                customer
        );

        account.setId(1L);
        account.setBalance(new BigDecimal("0.00"));

        when(accountService.createAccount(eq(1L), any(Account.class)))
                .thenReturn(account);

        mockMvc.perform(post("/api/customers/1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "accountType": "CURRENT",
                            "currencyCode": "GBP"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.accountNumber").value("1234567890123456"))
                .andExpect(jsonPath("$.accountType").value("CURRENT"))
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.currencyCode").value("GBP"));
    }

    @Test
    void shouldReturnBadRequestWhenRequestBodyIsMissing() throws Exception {

        mockMvc.perform(post("/api/customers/1/accounts"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("Request body is missing or contains invalid JSON"));
    }

    @Test
    void shouldReturnBadRequestForUnsupportedCurrency() throws Exception {

        when(accountService.createAccount(eq(1L), any(Account.class)))
                .thenThrow(new IllegalArgumentException("Unsupported currency: JPY"));

        mockMvc.perform(post("/api/customers/1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "accountType": "CURRENT",
                            "currencyCode": "JPY"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("Unsupported currency: JPY"));
    }

    @Test
    void shouldReturnNotFoundWhenCustomerDoesNotExist() throws Exception {

        when(accountService.getAccountsByCustomerId(33L))
                .thenThrow(new CustomerNotFoundException(33L));

        mockMvc.perform(get("/api/customers/33/accounts"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Customer with ID 33 was not found"));
    }

    @Test
    void shouldReturnCustomerAccountsSuccessfully() throws Exception {

        Customer customer = new Customer(
                "Haider",
                "Ali",
                "haider@example.com"
        );

        Account account = new Account(
                "1234567890123456",
                AccountType.CURRENT,
                "GBP",
                customer
        );

        account.setId(1L);

        when(accountService.getAccountsByCustomerId(1L))
                .thenReturn(List.of(account));

        mockMvc.perform(get("/api/customers/1/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].accountNumber")
                        .value("1234567890123456"))
                .andExpect(jsonPath("$[0].accountType").value("CURRENT"))
                .andExpect(jsonPath("$[0].currencyCode").value("GBP"));
    }
}