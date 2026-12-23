package com.jpm.banking_platform.controller;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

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
                transactionService.deposit(accountNumber, request.getAmount())
        );
    }

    @PostMapping("/withdraw")
    public TransactionResponse withdraw(
            @PathVariable String accountNumber,
            @Valid @RequestBody CreateTransactionRequest request) {

        return new TransactionResponse(
                transactionService.withdraw(accountNumber, request.getAmount())
        );
    }

    @GetMapping
    public List<TransactionResponse> getTransactionHistory(
            @PathVariable String accountNumber) {

        return transactionService.getTransactionsByAccountNumber(accountNumber)
                .stream()
                .map(TransactionResponse::new)
                .toList();
    }
}