package com.jpm.banking_platform.service;

import com.jpm.banking_platform.entity.Account;
import java.util.List;

public interface AccountService {

    Account createAccount(Long customerId, Account account);

    Account getAccountByNumber(String accountNumber);

    List<Account> getAccountsByCustomerId(Long customerId);
}