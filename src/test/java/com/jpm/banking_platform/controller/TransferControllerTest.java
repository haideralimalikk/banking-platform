
package com.jpm.banking_platform.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.jpm.banking_platform.entity.Transaction;
import com.jpm.banking_platform.entity.TransactionType;
import com.jpm.banking_platform.service.TransactionService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TransferController.class)
class TransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    private final String transferJson = """
            {
                "sourceAccountNumber": "1111111111111111",
                "destinationAccountNumber": "2222222222222222",
                "amount": 100.00
            }
            """;

    @Test
    void transferShouldReturnTwoTransactionResponses() throws Exception {

        Transaction withdrawal = mock(Transaction.class);
        Transaction deposit = mock(Transaction.class);

        when(withdrawal.getId()).thenReturn(1L);
        when(withdrawal.getReference()).thenReturn("REF-WITHDRAWAL");
        when(withdrawal.getType()).thenReturn(TransactionType.WITHDRAWAL);
        when(withdrawal.getAmount()).thenReturn(new BigDecimal("100.00"));
        when(withdrawal.getCurrencyCode()).thenReturn("GBP");
        when(withdrawal.getTimestamp()).thenReturn(LocalDateTime.now());
        when(withdrawal.getDescription())
                .thenReturn("Money transferred to 2222222222222222");

        when(deposit.getId()).thenReturn(2L);
        when(deposit.getReference()).thenReturn("REF-DEPOSIT");
        when(deposit.getType()).thenReturn(TransactionType.DEPOSIT);
        when(deposit.getAmount()).thenReturn(new BigDecimal("100.00"));
        when(deposit.getCurrencyCode()).thenReturn("GBP");
        when(deposit.getTimestamp()).thenReturn(LocalDateTime.now());
        when(deposit.getDescription())
                .thenReturn("Money received from 1111111111111111");

        when(transactionService.transfer(
                anyString(),
                anyString(),
                any(BigDecimal.class),
                anyString()
        )).thenReturn(List.of(withdrawal, deposit));

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "controller-test-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$[0].amount").value(100.00))
                .andExpect(jsonPath("$[0].currencyCode").value("GBP"))
                .andExpect(jsonPath("$[1].type").value("DEPOSIT"))
                .andExpect(jsonPath("$[1].amount").value(100.00))
                .andExpect(jsonPath("$[1].currencyCode").value("GBP"));

        verify(transactionService).transfer(
                "1111111111111111",
                "2222222222222222",
                new BigDecimal("100.00"),
                "controller-test-001"
        );
    }

    @Test
    void transferShouldRejectBlankSourceAccount() throws Exception {

        String json = """
                {
                    "sourceAccountNumber": "",
                    "destinationAccountNumber": "2222222222222222",
                    "amount": 100.00
                }
                """;

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "test-key-002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transferShouldRejectBlankDestinationAccount() throws Exception {

        String json = """
                {
                    "sourceAccountNumber": "1111111111111111",
                    "destinationAccountNumber": "",
                    "amount": 100.00
                }
                """;

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "test-key-003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transferShouldRejectMissingAmount() throws Exception {

        String json = """
                {
                    "sourceAccountNumber": "1111111111111111",
                    "destinationAccountNumber": "2222222222222222"
                }
                """;

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "test-key-004")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transferShouldRejectZeroAmount() throws Exception {

        String json = """
                {
                    "sourceAccountNumber": "1111111111111111",
                    "destinationAccountNumber": "2222222222222222",
                    "amount": 0
                }
                """;

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "test-key-005")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transferShouldReturnBadRequestWhenServiceRejectsTransfer()
            throws Exception {

        when(transactionService.transfer(
                anyString(),
                anyString(),
                any(BigDecimal.class),
                anyString()
        )).thenThrow(new IllegalArgumentException("Insufficient balance"));

        mockMvc.perform(post("/api/accounts/transfer")
                        .header("Idempotency-Key", "test-key-006")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson))
                .andExpect(status().isBadRequest());
    }
}
