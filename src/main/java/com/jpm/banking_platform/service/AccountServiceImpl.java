package com.jpm.banking_platform.service;

import com.jpm.banking_platform.entity.Account;
import com.jpm.banking_platform.entity.Customer;
import com.jpm.banking_platform.repository.AccountRepository;
import com.jpm.banking_platform.repository.CustomerRepository;
import com.jpm.banking_platform.service.AccountService;
import com.jpm.banking_platform.validation.MoneyValidator;
import com.jpm.banking_platform.validation.CurrencyValidator;
import com.jpm.banking_platform.exception.CustomerNotFoundException;
import com.jpm.banking_platform.exception.AccountNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    public AccountServiceImpl(
            AccountRepository accountRepository,
            CustomerRepository customerRepository) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    @Transactional
    public Account createAccount(Long customerId, Account account) {

        if (!CurrencyValidator.isSupported(account.getCurrencyCode())) {
            throw new IllegalArgumentException(
                    "Unsupported currency: " + account.getCurrencyCode()
            );
        }

        if (!MoneyValidator.hasValidPrecision(
        account.getBalance(),
        account.getCurrencyCode())) {

            throw new IllegalArgumentException(
                    "Invalid monetary precision for currency: "
                            + account.getCurrencyCode()
            );
        }

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));

        String accountNumber;

        do {
            accountNumber = UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, 16);
        } while (accountRepository.existsByAccountNumber(accountNumber));

        account.setAccountNumber(accountNumber);
        account.setCustomer(customer);

        return accountRepository.save(account);
    }

    @Override
    public Account getAccountByNumber(String accountNumber) {

        return accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    @Override
    public List<Account> getAccountsByCustomerId(Long customerId) {

        if (!customerRepository.existsById(customerId)) {
            throw new CustomerNotFoundException(customerId);
        }

        return accountRepository.findByCustomerId(customerId);
    }
}