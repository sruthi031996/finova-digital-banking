package com.finova.banking.account.service;

import com.finova.banking.account.dto.AccountBalanceResponse;
import com.finova.banking.account.dto.AccountResponse;
import com.finova.banking.account.dto.CreateAccountRequest;
import com.finova.banking.account.dto.UpdateAccountStatusRequest;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;

import com.finova.banking.account.generator.AccountNumberGenerator;
import com.finova.banking.account.mapper.AccountMapper;
import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.ResourceNotFoundException;
import com.finova.banking.common.exception.VersionConflictException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;

    private final CustomerRepository customerRepository;

    private final AccountMapper accountMapper;

    private final AccountNumberGenerator accountNumberGenerator;

    // ==============================
    // Create Account
    // ==============================

    @Override
    @Transactional
    public AccountResponse createAccount(
            CreateAccountRequest request) {

        Customer customer = customerRepository.findByIdForShare(
                request.customerId()).orElseThrow(
                        () -> new ResourceNotFoundException(
                                "Customer not found"));

        validateCustomerEligibility(customer);

        String accountNumber = accountNumberGenerator.generateAccountNumber();

        Account account = accountMapper.toEntity(
                request,
                customer,
                accountNumber);

        Account savedAccount = accountRepository.saveAndFlush(account);

        log.info(
                "Account created successfully. Account ID: {}",
                savedAccount.getId());

        return accountMapper.toResponse(savedAccount);
    }

    // ==============================
    // Retrieve Account by ID
    // ==============================

    @Override
    public AccountResponse getAccountById(UUID id) {

        Account account = findAccountOrThrow(id);

        return accountMapper.toResponse(account);
    }

    // ==============================
    // Retrieve Account by Number
    // ==============================

    @Override
    public AccountResponse getAccountByNumber(
            String accountNumber) {

        validateAccountNumber(accountNumber);

        Account account = accountRepository
                .findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Account not found"));

        return accountMapper.toResponse(account);
    }

    // ==============================
    // Retrieve All Accounts
    // ==============================

    @Override
    public Page<AccountResponse> getAllAccounts(
            Pageable pageable) {

        return accountRepository.findAll(pageable)
                .map(accountMapper::toResponse);
    }

    // ==============================
    // Retrieve Customer Accounts
    // ==============================

    @Override
    public Page<AccountResponse> getAccountsByCustomer(
            UUID customerId,
            Pageable pageable) {

        findCustomerOrThrow(customerId);

        return accountRepository
                .findByCustomer_Id(customerId, pageable)
                .map(accountMapper::toResponse);
    }

    // ==============================
    // Filter Accounts
    // ==============================

    @Override
    public Page<AccountResponse> filterAccounts(
            AccountStatus status,
            AccountType accountType,
            Pageable pageable) {

        if (status != null && accountType != null) {

            return accountRepository
                    .findByStatusAndAccountType(
                            status,
                            accountType,
                            pageable)
                    .map(accountMapper::toResponse);
        }

        if (status != null) {

            return accountRepository
                    .findByStatus(status, pageable)
                    .map(accountMapper::toResponse);
        }

        if (accountType != null) {

            return accountRepository
                    .findByAccountType(accountType, pageable)
                    .map(accountMapper::toResponse);
        }

        return accountRepository.findAll(pageable)
                .map(accountMapper::toResponse);
    }

    // ==============================
    // Retrieve Account Balance
    // ==============================

    @Override
    public AccountBalanceResponse getAccountBalance(
            UUID id) {

        Account account = findAccountOrThrow(id);

        return accountMapper.toBalanceResponse(account);
    }

    // ==============================
    // Update Account Status
    // ==============================

    @Override
    @Transactional
    public AccountResponse updateAccountStatus(
            UUID id,
            UpdateAccountStatusRequest request) {

        Account account = findAccountOrThrow(id);

        validateVersion(account, request.version());

        AccountStatus currentStatus = account.getStatus();

        AccountStatus requestedStatus = request.status();

        if (currentStatus == requestedStatus) {

            return accountMapper.toResponse(account);
        }

        validateStatusTransition(
                currentStatus,
                requestedStatus);

        if (requestedStatus == AccountStatus.CLOSED) {

            validateAccountClosure(account);
        }

        account.setStatus(requestedStatus);

        Account updatedAccount = accountRepository.saveAndFlush(account);

        log.info(
                "Account status updated. Account ID: {}, Status: {}",
                updatedAccount.getId(),
                updatedAccount.getStatus());

        return accountMapper.toResponse(updatedAccount);
    }

    // ==============================
    // Private Helper Methods
    // ==============================

    private Account findAccountOrThrow(UUID id) {

        return accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Account not found"));
    }

    private Customer findCustomerOrThrow(UUID id) {

        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Customer not found"));
    }

    private void validateCustomerEligibility(
            Customer customer) {

        if (customer.getStatus() != CustomerStatus.ACTIVE) {

            throw new BusinessRuleException(
                    "Only active customers can open accounts");
        }
    }

    private void validateAccountNumber(
            String accountNumber) {

        if (accountNumber == null
                || !accountNumber.matches("[0-9]{12}")) {

            throw new BusinessRuleException(
                    "Account number must contain exactly 12 digits");
        }
    }

    private void validateVersion(
            Account account,
            Long requestedVersion) {

        if (!Objects.equals(
                account.getVersion(),
                requestedVersion)) {

            throw new VersionConflictException(
                    "Account version is outdated");
        }
    }

    private void validateStatusTransition(
            AccountStatus currentStatus,
            AccountStatus requestedStatus) {

        boolean validTransition = switch (currentStatus) {

            case ACTIVE ->
                requestedStatus == AccountStatus.FROZEN
                        || requestedStatus == AccountStatus.CLOSED;

            case FROZEN ->
                requestedStatus == AccountStatus.ACTIVE
                        || requestedStatus == AccountStatus.CLOSED;

            case CLOSED -> false;
        };

        if (!validTransition) {

            throw new BusinessRuleException(
                    "Invalid account status transition from "
                            + currentStatus
                            + " to "
                            + requestedStatus);
        }
    }

    private void validateAccountClosure(Account account) {

        if (account.getBalance()
                .compareTo(BigDecimal.ZERO) != 0) {

            throw new BusinessRuleException(
                    "Account balance must be zero before closing");
        }
    }
}