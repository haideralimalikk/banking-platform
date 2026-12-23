package com.jpm.banking_platform.service;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.exception.CustomerNotFoundException;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.service.AccountServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private AccountServiceImpl accountService;

    @Test
    void shouldCreateGbpAccountSuccessfully() {

        Customer customer = new Customer(
                "Haider", "Ali", "haider@example.com");

        Account account = new Account(
                null, AccountType.CURRENT, "GBP", customer);

        when(customerRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        when(accountRepository.existsByAccountNumber(anyString()))
                .thenReturn(false);

        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Account result = accountService.createAccount(1L, account);

        assertNotNull(result);
        assertNotNull(result.getAccountNumber());
        assertEquals("GBP", result.getCurrencyCode());
        assertEquals(customer, result.getCustomer());

        verify(accountRepository).save(account);
    }

    @Test
    void shouldRejectUnsupportedCurrency() {

        Account account = new Account(
                null, AccountType.CURRENT, "JPY", null);

        assertThrows(IllegalArgumentException.class,
                () -> accountService.createAccount(1L, account));

        verify(customerRepository, never()).findById(anyLong());
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void shouldRejectInvalidMonetaryPrecision() {

        Customer customer = new Customer(
                "Haider", "Ali", "haider@example.com");

        Account account = new Account(
                null, AccountType.CURRENT, "GBP", customer);

        account.setBalance(new java.math.BigDecimal("100.555"));

        assertThrows(IllegalArgumentException.class,
                () -> accountService.createAccount(1L, account));

        verify(customerRepository, never()).findById(anyLong());
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void shouldRejectAccountWhenCustomerDoesNotExist() {

        Customer customer = new Customer(
                "Haider", "Ali", "haider@example.com");

        Account account = new Account(
                null, AccountType.CURRENT, "GBP", customer);

        when(customerRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(CustomerNotFoundException.class,
                () -> accountService.createAccount(99L, account));

        verify(accountRepository, never()).save(any(Account.class));
    }
}