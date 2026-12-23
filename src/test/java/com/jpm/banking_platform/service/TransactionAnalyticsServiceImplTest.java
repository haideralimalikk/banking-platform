package com.jpm.banking_platform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import com.jpm.banking_platform.dto.TransactionAnalyticsResponse;
import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.TransactionRepository;
import com.jpm.banking_platform.projection.TransactionAnalyticsProjection;
import com.jpm.banking_platform.exception.AccountNotFoundException;

@ExtendWith(MockitoExtension.class)
class TransactionAnalyticsServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionAnalyticsProjection projection;

    @InjectMocks
    private TransactionAnalyticsServiceImpl analyticsService;

    private Transaction createTransaction(
            String reference,
            TransactionType type,
            String amount) {

        return new Transaction(
                reference,
                null,
                type,
                new BigDecimal(amount),
                "GBP",
                type.name()
        );
    }

    @Test
    void shouldCalculateTotalDeposits() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "1000"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF3", TransactionType.DEPOSIT, "500")
        );

        BigDecimal result =
                analyticsService.calculateTotalDeposits(transactions);

        assertEquals(new BigDecimal("1500"), result);
    }

    @Test
    void shouldCalculateTotalWithdrawals() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "1000"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF3", TransactionType.WITHDRAWAL, "300")
        );

        BigDecimal result =
                analyticsService.calculateTotalWithdrawals(transactions);

        assertEquals(new BigDecimal("500"), result);
    }

    @Test
    void shouldCalculateLargestDeposit() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "500"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "2000"),
                createTransaction("REF3", TransactionType.DEPOSIT, "1500")
        );

        BigDecimal result =
                analyticsService.calculateLargestDeposit(transactions);

        assertEquals(new BigDecimal("1500"), result);
    }

    @Test
    void shouldCalculateLargestWithdrawal() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "500"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "2000"),
                createTransaction("REF3", TransactionType.WITHDRAWAL, "1500")
        );

        BigDecimal result =
                analyticsService.calculateLargestWithdrawal(transactions);

        assertEquals(new BigDecimal("2000"), result);
    }

    @Test
    void shouldReturnZeroWhenNoDepositsExist() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "300")
        );

        BigDecimal result =
                analyticsService.calculateLargestDeposit(transactions);

        assertEquals(BigDecimal.ZERO, result);
    }

    @Test
    void shouldReturnZeroWhenNoWithdrawalsExist() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "200"),
                createTransaction("REF2", TransactionType.DEPOSIT, "300")
        );

        BigDecimal result =
                analyticsService.calculateLargestWithdrawal(transactions);

        assertEquals(BigDecimal.ZERO, result);
    }

    @Test
    void shouldCalculateAverageTransactionAmount() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "100"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF3", TransactionType.DEPOSIT, "200")
        );

        BigDecimal result =
                analyticsService.calculateAverageTransactionAmount(transactions);

        assertEquals(new BigDecimal("166.67"), result);
    }

    @Test
    void shouldCalculateTotalTransactions() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "100"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF3", TransactionType.DEPOSIT, "200")
        );

        int result =
                analyticsService.calculateTotalTransactions(transactions);

        assertEquals(3, result);
    }

    @Test
    void shouldReturnZeroCountForEmptyList() {

        int result =
                analyticsService.calculateTotalTransactions(List.of());

        assertEquals(0, result);
    }

    @Test
    void shouldReturnZeroAverageForEmptyList() {

        BigDecimal result =
                analyticsService.calculateAverageTransactionAmount(List.of());

        assertEquals(BigDecimal.ZERO, result);
    }

    @Test
    void shouldCalculateAverageForSingleTransaction() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "100")
        );

        BigDecimal result =
                analyticsService.calculateAverageTransactionAmount(transactions);

        assertEquals(new BigDecimal("100.00"), result);
    }

    @Test
    void shouldCalculateTotalsByType() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "1000"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF3", TransactionType.DEPOSIT, "500"),
                createTransaction("REF4", TransactionType.WITHDRAWAL, "300")
        );

        Map<TransactionType, BigDecimal> result =
                analyticsService.calculateTotalsByType(transactions);

        assertEquals(
                new BigDecimal("1500"),
                result.get(TransactionType.DEPOSIT)
        );

        assertEquals(
                new BigDecimal("500"),
                result.get(TransactionType.WITHDRAWAL)
        );

        assertEquals(2, result.size());
    }

    @Test
    void shouldReturnEmptyMapForEmptyTransactions() {

        Map<TransactionType, BigDecimal> result =
                analyticsService.calculateTotalsByType(List.of());

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldGroupTransactionsWithOnlyDeposits() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "1000"),
                createTransaction("REF2", TransactionType.DEPOSIT, "500")
        );

        Map<TransactionType, BigDecimal> result =
                analyticsService.calculateTotalsByType(transactions);

        assertEquals(
                new BigDecimal("1500"),
                result.get(TransactionType.DEPOSIT)
        );

        assertEquals(1, result.size());
    }

    @Test
    void shouldReturnTopFiveTransactions() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "200"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "1500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "300"),
                createTransaction("REF4", TransactionType.DEPOSIT, "2500"),
                createTransaction("REF5", TransactionType.WITHDRAWAL, "800"),
                createTransaction("REF6", TransactionType.DEPOSIT, "100"),
                createTransaction("REF7", TransactionType.DEPOSIT, "1200")
        );

        List<Transaction> result =
                analyticsService.findTopFiveTransactions(transactions);

        assertEquals(5, result.size());

        List<BigDecimal> expected = List.of(
                new BigDecimal("2500"),
                new BigDecimal("1500"),
                new BigDecimal("1200"),
                new BigDecimal("800"),
                new BigDecimal("300")
        );

        List<BigDecimal> actual = result.stream()
                .map(t -> t.getAmount())
                .toList();

        assertEquals(expected, actual);
    }

    @Test
    void shouldReturnAllWhenFewerThanFiveTransactions() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "200"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "1500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "300")
        );

        List<Transaction> result =
                analyticsService.findTopFiveTransactions(transactions);

        assertEquals(3, result.size());

        List<BigDecimal> expected = List.of(
                new BigDecimal("1500"),
                new BigDecimal("300"),
                new BigDecimal("200")
        );

        List<BigDecimal> actual = result.stream()
                .map(t -> t.getAmount())
                .toList();

        assertEquals(expected, actual);
    }

    @Test
    void shouldReturnEmptyListForTopFiveWhenEmpty() {

        List<Transaction> result =
                analyticsService.findTopFiveTransactions(List.of());

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldPreserveOrderForEqualAmounts() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "500"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "500"),
                createTransaction("REF4", TransactionType.DEPOSIT, "500")
        );

        List<Transaction> result =
                analyticsService.findTopFiveTransactions(transactions);

        assertEquals(4, result.size());

        List<String> expectedReferences = List.of(
                "REF1", "REF2", "REF3", "REF4"
        );

        List<String> actualReferences = result.stream()
                .map(t -> t.getReference())
                .toList();

        assertEquals(expectedReferences, actualReferences);
    }

    @Test
    void shouldNotModifyOriginalTransactionList() {

        List<Transaction> transactions = new ArrayList<>(List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "200"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "1500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "300")
        ));

        List<Transaction> originalTransactions =
                List.copyOf(transactions);

        analyticsService.findTopFiveTransactions(transactions);

        assertEquals(originalTransactions, transactions);
    }

    @Test
    void shouldReturnSameResultsAsSortingImplementation() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "200"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "1500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "300"),
                createTransaction("REF4", TransactionType.DEPOSIT, "2500"),
                createTransaction("REF5", TransactionType.WITHDRAWAL, "800"),
                createTransaction("REF6", TransactionType.DEPOSIT, "100"),
                createTransaction("REF7", TransactionType.DEPOSIT, "1200")
        );

        List<Transaction> expected =
                analyticsService.findTopFiveTransactions(transactions);

        List<Transaction> actual =
                analyticsService.findTopFiveTransactionsOptimized(transactions);

        assertEquals(expected, actual);
    }

    @Test
    void shouldReturnEmptyListFromOptimizedMethod() {

        List<Transaction> result =
                analyticsService.findTopFiveTransactionsOptimized(List.of());

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldHandleFewerThanFiveTransactionsFromOptimizedMethod() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "200"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "1500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "300")
        );

        List<Transaction> result =
                analyticsService.findTopFiveTransactionsOptimized(transactions);

        assertEquals(3, result.size());

        List<BigDecimal> expected = List.of(
                new BigDecimal("1500"),
                new BigDecimal("300"),
                new BigDecimal("200")
        );

        List<BigDecimal> actual = result.stream()
                .map(t -> t.getAmount())
                .toList();

        assertEquals(expected, actual);
    }

    @Test
    void shouldPreserveEqualAmountOrderFromOptimizedMethod() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "500"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "500"),
                createTransaction("REF4", TransactionType.DEPOSIT, "500")
        );

        List<Transaction> result =
                analyticsService.findTopFiveTransactionsOptimized(transactions);

        assertEquals(4, result.size());

        List<String> expectedReferences = List.of(
                "REF1", "REF2", "REF3", "REF4"
        );

        List<String> actualReferences = result.stream()
                .map(t -> t.getReference())
                .toList();

        assertEquals(expectedReferences, actualReferences);
    }

    @Test
    void shouldHandleEqualAmountsAtHeapBoundary() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "500"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "500"),
                createTransaction("REF3", TransactionType.DEPOSIT, "500"),
                createTransaction("REF4", TransactionType.DEPOSIT, "500"),
                createTransaction("REF5", TransactionType.WITHDRAWAL, "500"),
                createTransaction("REF6", TransactionType.DEPOSIT, "500")
        );

        List<Transaction> result =
                analyticsService.findTopFiveTransactionsOptimized(transactions);

        assertEquals(5, result.size());

        List<String> expectedReferences = List.of(
                "REF1", "REF2", "REF3", "REF4", "REF5"
        );

        List<String> actualReferences = result.stream()
                .map(t -> t.getReference())
                .toList();

        assertEquals(expectedReferences, actualReferences);
    }

    @Test
    void shouldDetectDuplicateTransactionReferences() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "100"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF1", TransactionType.DEPOSIT, "300"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "400")
        );

        Set<String> result =
                analyticsService.findDuplicateReferences(transactions);

        assertEquals(Set.of("REF1", "REF2"), result);
    }

    @Test
    void shouldReturnEmptySetWhenReferencesAreUnique() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "100"),
                createTransaction("REF2", TransactionType.WITHDRAWAL, "200"),
                createTransaction("REF3", TransactionType.DEPOSIT, "300")
        );

        Set<String> result =
                analyticsService.findDuplicateReferences(transactions);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnEmptySetForEmptyTransactions() {

        Set<String> result =
                analyticsService.findDuplicateReferences(List.of());

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnDuplicateReferenceOnlyOnce() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "100"),
                createTransaction("REF1", TransactionType.DEPOSIT, "200"),
                createTransaction("REF1", TransactionType.DEPOSIT, "300")
        );

        Set<String> result =
                analyticsService.findDuplicateReferences(transactions);

        assertEquals(Set.of("REF1"), result);
    }

    @Test
    void shouldReturnEmptySetForSingleTransaction() {

        List<Transaction> transactions = List.of(
                createTransaction("REF1", TransactionType.DEPOSIT, "100")
        );

        Set<String> result =
                analyticsService.findDuplicateReferences(transactions);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldGenerateAnalyticsSuccessfully() {

        String accountNumber = "ACC123";

        Account account = mock(Account.class);

        when(account.getCurrencyCode()).thenReturn("GBP");
        when(account.getId()).thenReturn(1L);

        when(accountRepository.findByAccountNumber(accountNumber))
                .thenReturn(Optional.of(account));

        when(transactionRepository.findAnalyticsByAccountId(1L))
                .thenReturn(projection);
        when(projection.getTotalDeposits()).thenReturn(new BigDecimal("1500"));
        when(projection.getTotalWithdrawals()).thenReturn(new BigDecimal("500"));
        when(projection.getLargestDeposit()).thenReturn(new BigDecimal("1000"));
        when(projection.getLargestWithdrawal()).thenReturn(new BigDecimal("300"));
        when(projection.getTotalTransactions()).thenReturn(4L);
        when(projection.getAverageTransactionAmount()).thenReturn(new BigDecimal("500.0000"));
        when(projection.getDepositCount()).thenReturn(2L);
        when(projection.getWithdrawalCount()).thenReturn(2L);

        TransactionAnalyticsResponse result =
                analyticsService.generateAnalytics(accountNumber);

        assertEquals(accountNumber, result.accountNumber());
        assertEquals("GBP", result.currencyCode());

        assertEquals(new BigDecimal("1500"), result.totalDeposits());
        assertEquals(new BigDecimal("500"), result.totalWithdrawals());

        assertEquals(new BigDecimal("1000"), result.largestDeposit());
        assertEquals(new BigDecimal("300"), result.largestWithdrawal());

        assertEquals(4, result.totalTransactions());

        assertEquals(
                new BigDecimal("500.00"),
                result.averageTransactionAmount()
        );

        assertEquals(
                Map.of(
                        TransactionType.DEPOSIT, new BigDecimal("1500"),
                        TransactionType.WITHDRAWAL, new BigDecimal("500")
                ),
                result.totalsByType()
        );

        verify(accountRepository).findByAccountNumber(accountNumber);

        verify(transactionRepository).findAnalyticsByAccountId(1L);
    }

    @Test
    void shouldThrowExceptionWhenAccountDoesNotExist() {

        String accountNumber = "INVALID";

        when(accountRepository.findByAccountNumber(accountNumber))
                .thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> analyticsService.generateAnalytics(accountNumber)
        );

        verify(accountRepository).findByAccountNumber(accountNumber);

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldGenerateAnalyticsForEmptyTransactionHistory() {

        String accountNumber = "ACC123";

        Account account = mock(Account.class);

        when(account.getCurrencyCode()).thenReturn("GBP");
        when(account.getId()).thenReturn(1L);

        when(accountRepository.findByAccountNumber(accountNumber))
                .thenReturn(Optional.of(account));

        when(transactionRepository.findAnalyticsByAccountId(1L))
                .thenReturn(projection);
        when(projection.getTotalDeposits()).thenReturn(BigDecimal.ZERO);
        when(projection.getTotalWithdrawals()).thenReturn(BigDecimal.ZERO);
        when(projection.getLargestDeposit()).thenReturn(BigDecimal.ZERO);
        when(projection.getLargestWithdrawal()).thenReturn(BigDecimal.ZERO);
        when(projection.getTotalTransactions()).thenReturn(0L);
        when(projection.getDepositCount()).thenReturn(0L);
        when(projection.getWithdrawalCount()).thenReturn(0L);

        TransactionAnalyticsResponse result =
                analyticsService.generateAnalytics(accountNumber);

        assertEquals(accountNumber, result.accountNumber());
        assertEquals("GBP", result.currencyCode());

        assertEquals(BigDecimal.ZERO, result.totalDeposits());
        assertEquals(BigDecimal.ZERO, result.totalWithdrawals());
        assertEquals(BigDecimal.ZERO, result.largestDeposit());
        assertEquals(BigDecimal.ZERO, result.largestWithdrawal());
        assertEquals(BigDecimal.ZERO, result.averageTransactionAmount());

        assertEquals(0, result.totalTransactions());

        assertTrue(result.totalsByType().isEmpty());
    }
}