package com.jpm.banking_platform.service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.CompletionException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.jpm.banking_platform.dto.DashboardResponse;
import com.jpm.banking_platform.dto.TransactionAnalyticsResponse;
import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.AccountType;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.exception.AccountNotFoundException;
import com.jpm.banking_platform.repository.AccountRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionAnalyticsService analyticsService;

    private DashboardServiceImpl dashboardService;

    @BeforeEach
    void setUp() {

        Executor executor = Runnable::run;

        dashboardService = new DashboardServiceImpl(
                accountRepository,
                analyticsService,
                executor);
    }

    @Test
    void shouldRetrieveDashboardSuccessfully() {

        Customer customer = new Customer(
                "Haider", "Ali", "haider@test.com");

        Account account = new Account(
                "ACC001",
                AccountType.CURRENT,
                "GBP",
                customer);

        account.setBalance(new BigDecimal("70"));

        TransactionAnalyticsResponse analytics = new TransactionAnalyticsResponse(
                "ACC001",
                "GBP",
                new BigDecimal("100"),
                new BigDecimal("30"),
                new BigDecimal("100"),
                new BigDecimal("30"),
                2,
                new BigDecimal("65"),
                Map.of(
                        TransactionType.DEPOSIT,
                        new BigDecimal("100"),
                        TransactionType.WITHDRAWAL,
                        new BigDecimal("30")));

        when(accountRepository.findByAccountNumber("ACC001"))
                .thenReturn(Optional.of(account));

        when(analyticsService.generateAnalytics("ACC001"))
                .thenReturn(analytics);

        DashboardResponse response = dashboardService.getDashboard("ACC001").join();

        assertNotNull(response);
        assertEquals("ACC001", response.account().getAccountNumber());

        assertEquals(
                0,
                new BigDecimal("70")
                        .compareTo(response.account().getBalance()));

        assertEquals(analytics, response.analytics());

        verify(accountRepository).findByAccountNumber("ACC001");
        verify(analyticsService).generateAnalytics("ACC001");
    }

    @Test
    void shouldFailWhenAccountDoesNotExist() {

        when(accountRepository.findByAccountNumber("INVALID"))
                .thenReturn(Optional.empty());

        when(analyticsService.generateAnalytics("INVALID"))
                .thenThrow(new AccountNotFoundException("INVALID"));

        CompletionException exception = assertThrows(
                CompletionException.class,
                () -> dashboardService.getDashboard("INVALID").join());

        assertInstanceOf(
                AccountNotFoundException.class,
                exception.getCause());

        verify(accountRepository).findByAccountNumber("INVALID");
        verify(analyticsService).generateAnalytics("INVALID");
    }

    @Test
    void shouldFailWhenAnalyticsServiceFails() {

        Customer customer = new Customer(
                "Haider", "Ali", "haider@test.com");

        Account account = new Account(
                "ACC001",
                AccountType.CURRENT,
                "GBP",
                customer);

        account.setBalance(new BigDecimal("5000"));

        when(accountRepository.findByAccountNumber("ACC001"))
                .thenReturn(Optional.of(account));

        when(analyticsService.generateAnalytics("ACC001"))
                .thenThrow(new IllegalStateException(
                        "Analytics service unavailable"));

        CompletionException exception = assertThrows(
                CompletionException.class,
                () -> dashboardService.getDashboard("ACC001").join());

        assertInstanceOf(
                IllegalStateException.class,
                exception.getCause());

        assertEquals(
                "Analytics service unavailable",
                exception.getCause().getMessage());

        verify(accountRepository).findByAccountNumber("ACC001");
        verify(analyticsService).generateAnalytics("ACC001");
    }
}