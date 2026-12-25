package com.jpm.banking_platform.controller;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;

import com.jpm.banking_platform.dto.PageResponse;
import com.jpm.banking_platform.dto.CreateTransactionRequest;
import com.jpm.banking_platform.dto.TransactionResponse;
import com.jpm.banking_platform.service.TransactionService;

@RestController
@RequestMapping("/api/accounts/{accountNumber}/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/deposit")
    public TransactionResponse deposit(
            @PathVariable String accountNumber,
            @Valid @RequestBody CreateTransactionRequest request) {

        return new TransactionResponse(
                transactionService.deposit(accountNumber, request.getAmount()));
    }

    @PostMapping("/withdraw")
    public TransactionResponse withdraw(
            @PathVariable String accountNumber,
            @Valid @RequestBody CreateTransactionRequest request) {

        return new TransactionResponse(
                transactionService.withdraw(accountNumber, request.getAmount()));
    }

    @GetMapping
    public List<TransactionResponse> getTransactionHistory(
            @PathVariable String accountNumber) {

        return transactionService.getTransactionsByAccountNumber(accountNumber)
                .stream()
                .map(TransactionResponse::new)
                .toList();
    }

    @GetMapping("/paginated")
    public ResponseEntity<PageResponse<TransactionResponse>> getPaginatedTransactions(
            @PathVariable String accountNumber,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100");
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "timestamp", "id"));

        Page<TransactionResponse> transactions = transactionService
                .getTransactionsByAccountNumber(accountNumber, pageable)
                .map(TransactionResponse::new);

        return ResponseEntity.ok(new PageResponse<>(transactions));
    }
}