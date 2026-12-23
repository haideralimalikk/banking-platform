package com.jpm.banking_platform.controller;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.jpm.banking_platform.dto.AccountResponse;
import com.jpm.banking_platform.dto.CreateAccountRequest;
import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.service.AccountService;

@RestController
@RequestMapping("/api/customers/{customerId}/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public AccountResponse createAccount(
            @PathVariable Long customerId,
            @RequestBody CreateAccountRequest request) {

        Account account = new Account(
                null,
                request.getAccountType(),
                request.getCurrencyCode(),
                null
        );

        Account createdAccount = accountService.createAccount(customerId, account);

        return new AccountResponse(createdAccount);
    }

    @GetMapping
    public List<AccountResponse> getCustomerAccounts(@PathVariable Long customerId) {

        return accountService.getAccountsByCustomerId(customerId)
                .stream()
                .map(AccountResponse::new)
                .toList();
    }
}