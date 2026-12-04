package com.finova.banking.account.service;

import com.finova.banking.account.dto.AccountBalanceResponse;
import com.finova.banking.account.dto.AccountResponse;
import com.finova.banking.account.dto.CreateAccountRequest;
import com.finova.banking.account.dto.UpdateAccountStatusRequest;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface AccountService {

    AccountResponse createAccount(
            CreateAccountRequest request);

    AccountResponse getAccountById(UUID id);

    AccountResponse getAccountByNumber(
            String accountNumber);

    Page<AccountResponse> getAllAccounts(
            Pageable pageable);

    Page<AccountResponse> getAccountsByCustomer(
            UUID customerId,
            Pageable pageable);

    Page<AccountResponse> filterAccounts(
            AccountStatus status,
            AccountType accountType,
            Pageable pageable);

    AccountBalanceResponse getAccountBalance(
            UUID id);

    AccountResponse updateAccountStatus(
            UUID id,
            UpdateAccountStatusRequest request);
}