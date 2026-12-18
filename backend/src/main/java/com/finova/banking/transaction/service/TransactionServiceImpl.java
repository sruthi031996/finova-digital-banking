package com.finova.banking.transaction.service;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.ResourceNotFoundException;

import com.finova.banking.transaction.dto.*;
import com.finova.banking.transaction.entity.*;
import com.finova.banking.transaction.generator.TransactionReferenceGenerator;
import com.finova.banking.transaction.idempotency.TransactionRequestHasher;
import com.finova.banking.transaction.idempotency.TransactionIdempotencyService;
import com.finova.banking.transaction.mapper.TransactionMapper;
import com.finova.banking.transaction.repository.TransactionRepository;
import com.finova.banking.transaction.repository.TransactionEntryRepository;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import com.finova.banking.security.repository.UserRepository;
import com.finova.banking.security.service.CurrentUserService;

import org.springframework.security.access.AccessDeniedException;
import com.finova.banking.event.service.OutboxEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransactionServiceImpl
                implements TransactionService {

        private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");

        private final TransactionRepository transactionRepository;

        private final TransactionEntryRepository entryRepository;

        private final AccountRepository accountRepository;

        private final CustomerRepository customerRepository;

        private final TransactionMapper transactionMapper;

        private final TransactionReferenceGenerator referenceGenerator;

        private final TransactionRequestHasher requestHasher;

        private final TransactionIdempotencyService idempotencyService;

        private final CurrentUserService currentUserService;

        private final UserRepository userRepository;

        private final OutboxEventService outboxEventService;

        // ==========================================
        // Deposit
        // ==========================================

        @Override
        @Transactional(isolation = Isolation.READ_COMMITTED)
        public TransactionResponse deposit(
                        DepositRequest request,
                        UUID idempotencyKey) {
                FinovaUserPrincipal principal = currentUserService.requireCustomer();

                User initiatingUser = requireInitiatingUser(principal);

                validateAccountId(request.accountId());
                validateAmount(request.amount());
                validateDescription(request.description());

                validateAccountOwnership(
                                request.accountId(),
                                principal.getCustomerId());

                String requestHash = requestHasher.hashDeposit(request);

                Optional<Transaction> existingTransaction = idempotencyService.findExistingTransaction(
                                principal.getUserId(),
                                idempotencyKey,
                                requestHash);

                if (existingTransaction.isPresent()) {
                        return buildTransactionResponse(
                                        existingTransaction.get());
                }

                Account account = lockAccounts(
                                List.of(request.accountId())).get(request.accountId());

                BigDecimal amount = normalizeAmount(
                                request.amount());

                BigDecimal balanceBefore = account.getBalance();

                BigDecimal balanceAfter = balanceBefore.add(amount);

                validateMaximumBalance(balanceAfter);

                Transaction transaction = transactionMapper.toDepositEntity(
                                request,
                                account,
                                referenceGenerator.generateReferenceNumber(),
                                idempotencyKey,
                                requestHash);
                transaction.setInitiatedByUser(initiatingUser);

                Transaction savedTransaction = transactionRepository.saveAndFlush(transaction);

                TransactionEntry entry = transactionMapper.toEntryEntity(
                                savedTransaction,
                                account,
                                EntryType.CREDIT,
                                balanceBefore,
                                balanceAfter);

                account.setBalance(balanceAfter);

                accountRepository.saveAndFlush(account);

                TransactionEntry savedEntry = entryRepository.saveAndFlush(entry);

                outboxEventService.recordCompletedTransaction(savedTransaction);

                log.info(
                                "Deposit completed. Transaction ID: {}",
                                savedTransaction.getId());

                return transactionMapper.toResponse(
                                savedTransaction,
                                List.of(savedEntry));
        }

        // ==========================================
        // Withdrawal
        // ==========================================

        @Override
        @Transactional(isolation = Isolation.READ_COMMITTED)
        public TransactionResponse withdraw(
                        WithdrawalRequest request,
                        UUID idempotencyKey) {
                FinovaUserPrincipal principal = currentUserService.requireCustomer();

                User initiatingUser = requireInitiatingUser(principal);

                validateAccountId(request.accountId());
                validateAmount(request.amount());
                validateDescription(request.description());

                validateAccountOwnership(
                                request.accountId(),
                                principal.getCustomerId());

                String requestHash = requestHasher.hashWithdrawal(request);

                Optional<Transaction> existingTransaction = idempotencyService.findExistingTransaction(
                                principal.getUserId(),
                                idempotencyKey,
                                requestHash);

                if (existingTransaction.isPresent()) {
                        return buildTransactionResponse(
                                        existingTransaction.get());
                }

                Account account = lockAccounts(
                                List.of(request.accountId())).get(request.accountId());

                BigDecimal amount = normalizeAmount(
                                request.amount());

                BigDecimal balanceBefore = account.getBalance();

                validateSufficientFunds(
                                balanceBefore,
                                amount);

                BigDecimal balanceAfter = balanceBefore.subtract(amount);

                Transaction transaction = transactionMapper.toWithdrawalEntity(
                                request,
                                account,
                                referenceGenerator.generateReferenceNumber(),
                                idempotencyKey,
                                requestHash);
                transaction.setInitiatedByUser(initiatingUser);

                Transaction savedTransaction = transactionRepository.saveAndFlush(transaction);

                TransactionEntry entry = transactionMapper.toEntryEntity(
                                savedTransaction,
                                account,
                                EntryType.DEBIT,
                                balanceBefore,
                                balanceAfter);

                account.setBalance(balanceAfter);

                accountRepository.saveAndFlush(account);

                TransactionEntry savedEntry = entryRepository.saveAndFlush(entry);

                outboxEventService.recordCompletedTransaction(savedTransaction);

                log.info(
                                "Withdrawal completed. Transaction ID: {}",
                                savedTransaction.getId());

                return transactionMapper.toResponse(
                                savedTransaction,
                                List.of(savedEntry));
        }

        // ==========================================
        // Atomic Fund Transfer
        // ==========================================

        @Override
        @Transactional(isolation = Isolation.READ_COMMITTED)
        public TransactionResponse transfer(
                        TransferRequest request,
                        UUID idempotencyKey) {
                FinovaUserPrincipal principal = currentUserService.requireCustomer();

                User initiatingUser = requireInitiatingUser(principal);

                validateAccountId(request.sourceAccountId());
                validateAccountId(request.destinationAccountId());
                validateAmount(request.amount());
                validateDescription(request.description());

                if (request.sourceAccountId().equals(
                                request.destinationAccountId())) {

                        throw new BusinessRuleException(
                                        "Source and destination accounts must be different");
                }

                validateAccountOwnership(
                                request.sourceAccountId(),
                                principal.getCustomerId());

                validateAccountOwnership(
                                request.destinationAccountId(),
                                principal.getCustomerId());

                String requestHash = requestHasher.hashTransfer(request);

                Optional<Transaction> existingTransaction = idempotencyService.findExistingTransaction(
                                principal.getUserId(),
                                idempotencyKey,
                                requestHash);

                if (existingTransaction.isPresent()) {
                        return buildTransactionResponse(
                                        existingTransaction.get());
                }

                Map<UUID, Account> accounts = lockAccounts(
                                List.of(
                                                request.sourceAccountId(),
                                                request.destinationAccountId()));

                Account sourceAccount = accounts.get(request.sourceAccountId());

                Account destinationAccount = accounts.get(request.destinationAccountId());

                BigDecimal amount = normalizeAmount(
                                request.amount());

                BigDecimal sourceBalanceBefore = sourceAccount.getBalance();

                BigDecimal destinationBalanceBefore = destinationAccount.getBalance();

                validateSufficientFunds(
                                sourceBalanceBefore,
                                amount);

                BigDecimal sourceBalanceAfter = sourceBalanceBefore.subtract(amount);

                BigDecimal destinationBalanceAfter = destinationBalanceBefore.add(amount);

                validateMaximumBalance(
                                destinationBalanceAfter);

                Transaction transaction = transactionMapper.toTransferEntity(
                                request,
                                sourceAccount,
                                destinationAccount,
                                referenceGenerator.generateReferenceNumber(),
                                idempotencyKey,
                                requestHash);
                transaction.setInitiatedByUser(initiatingUser);

                Transaction savedTransaction = transactionRepository.saveAndFlush(transaction);

                TransactionEntry debitEntry = transactionMapper.toEntryEntity(
                                savedTransaction,
                                sourceAccount,
                                EntryType.DEBIT,
                                sourceBalanceBefore,
                                sourceBalanceAfter);

                TransactionEntry creditEntry = transactionMapper.toEntryEntity(
                                savedTransaction,
                                destinationAccount,
                                EntryType.CREDIT,
                                destinationBalanceBefore,
                                destinationBalanceAfter);

                sourceAccount.setBalance(
                                sourceBalanceAfter);

                destinationAccount.setBalance(
                                destinationBalanceAfter);

                accountRepository.saveAllAndFlush(
                                List.of(sourceAccount, destinationAccount));

                List<TransactionEntry> savedEntries = entryRepository.saveAllAndFlush(
                                List.of(debitEntry, creditEntry));

                outboxEventService.recordCompletedTransaction(savedTransaction);

                log.info(
                                "Transfer completed. Transaction ID: {}",
                                savedTransaction.getId());

                return transactionMapper.toResponse(
                                savedTransaction,
                                savedEntries);
        }

        // ==========================================
        // Transaction Retrieval
        // ==========================================

        @Override
        public TransactionResponse getTransactionById(
                        UUID id) {

                Transaction transaction = transactionRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Transaction not found"));

                return buildTransactionResponse(transaction);
        }

        @Override
        public TransactionResponse getTransactionByReference(
                        String referenceNumber) {

                if (referenceNumber == null
                                || !referenceNumber.matches(
                                                "^TXN[0-9]{12}$")) {

                        throw new BusinessRuleException(
                                        "Invalid transaction reference number");
                }

                Transaction transaction = transactionRepository.findByReferenceNumber(
                                referenceNumber).orElseThrow(
                                                () -> new ResourceNotFoundException(
                                                                "Transaction not found"));

                return buildTransactionResponse(transaction);
        }

        // ==========================================
        // Account Transaction History
        // ==========================================

        @Override
        public Page<TransactionHistoryResponse> getAccountHistory(
                        UUID accountId,
                        Instant startDate,
                        Instant endDate,
                        TransactionType transactionType,
                        Pageable pageable) {

                validateAccountId(accountId);

                if (!accountRepository.existsById(accountId)) {

                        throw new ResourceNotFoundException(
                                        "Account not found");
                }

                Instant effectiveStartDate = startDate == null
                                ? Instant.parse("1900-01-01T00:00:00Z")
                                : startDate;

                Instant effectiveEndDate = endDate == null
                                ? Instant.parse("9999-12-31T00:00:00Z")
                                : endDate;

                if (!effectiveStartDate.isBefore(
                                effectiveEndDate)) {

                        throw new BusinessRuleException(
                                        "Start date must be before end date");
                }

                return entryRepository.findAccountHistory(
                                accountId,
                                effectiveStartDate,
                                effectiveEndDate,
                                transactionType,
                                pageable).map(transactionMapper::toHistoryResponse);
        }

        // ==========================================
        // Database Locking
        // ==========================================

        private Map<UUID, Account> lockAccounts(
                        List<UUID> accountIds) {

                List<UUID> sortedAccountIds = accountIds.stream()
                                .distinct()
                                .sorted()
                                .toList();

                Map<UUID, UUID> accountCustomerIds = new HashMap<>();

                for (UUID accountId : sortedAccountIds) {

                        UUID customerId = accountRepository
                                        .findCustomerIdByAccountId(accountId)
                                        .orElseThrow(() -> new ResourceNotFoundException(
                                                        "Account not found"));

                        accountCustomerIds.put(
                                        accountId,
                                        customerId);
                }

                List<UUID> sortedCustomerIds = accountCustomerIds.values()
                                .stream()
                                .distinct()
                                .sorted()
                                .toList();

                // Acquire customer locks first.

                for (UUID customerId : sortedCustomerIds) {

                        Customer customer = customerRepository.findByIdForShare(
                                        customerId).orElseThrow(
                                                        () -> new ResourceNotFoundException(
                                                                        "Customer not found"));

                        if (customer.getStatus() != CustomerStatus.ACTIVE) {

                                throw new BusinessRuleException(
                                                "Only active customers can perform transactions");
                        }
                }

                // Acquire account locks in consistent order.

                Map<UUID, Account> lockedAccounts = new HashMap<>();

                for (UUID accountId : sortedAccountIds) {

                        Account account = accountRepository.findByIdForUpdate(
                                        accountId).orElseThrow(
                                                        () -> new ResourceNotFoundException(
                                                                        "Account not found"));

                        if (account.getStatus() != AccountStatus.ACTIVE) {

                                throw new BusinessRuleException(
                                                "Only active accounts can perform transactions");
                        }

                        if (!"USD".equals(account.getCurrency())) {

                                throw new BusinessRuleException(
                                                "Only USD transactions are supported");
                        }

                        lockedAccounts.put(accountId, account);
                }

                return lockedAccounts;
        }

        // ==========================================
        // Response Mapping
        // ==========================================

        private TransactionResponse buildTransactionResponse(
                        Transaction transaction) {

                List<TransactionEntry> entries = entryRepository
                                .findByTransaction_IdOrderByEntryTypeDesc(
                                                transaction.getId());

                return transactionMapper.toResponse(
                                transaction,
                                entries);
        }

        // ==========================================
        // Business Rule Validation
        // ==========================================

        private void validateAccountId(UUID accountId) {

                if (accountId == null) {

                        throw new BusinessRuleException(
                                        "Account ID is required");
                }
        }

        private void validateAmount(BigDecimal amount) {

                if (amount == null) {

                        throw new BusinessRuleException(
                                        "Amount is required");
                }

                if (amount.compareTo(BigDecimal.ZERO) <= 0) {

                        throw new BusinessRuleException(
                                        "Amount must be greater than zero");
                }

                if (amount.scale() > 2) {

                        throw new BusinessRuleException(
                                        "Amount must not exceed two decimal places");
                }

                if (amount.compareTo(MAX_AMOUNT) > 0) {

                        throw new BusinessRuleException(
                                        "Amount exceeds the maximum supported value");
                }
        }

        private void validateDescription(String description) {

                if (description != null
                                && description.length() > 255) {

                        throw new BusinessRuleException(
                                        "Description must not exceed 255 characters");
                }
        }

        private BigDecimal normalizeAmount(
                        BigDecimal amount) {

                return amount.setScale(
                                2,
                                RoundingMode.UNNECESSARY);
        }

        private void validateSufficientFunds(
                        BigDecimal balance,
                        BigDecimal amount) {

                if (balance.compareTo(amount) < 0) {

                        throw new BusinessRuleException(
                                        "Insufficient funds");
                }
        }

        private void validateMaximumBalance(
                        BigDecimal balance) {

                if (balance.compareTo(MAX_AMOUNT) > 0) {

                        throw new BusinessRuleException(
                                        "Resulting balance exceeds the maximum supported value");
                }
        }

        private void validateAccountOwnership(
                        UUID accountId,
                        UUID customerId) {

                boolean owned = accountId != null
                                && customerId != null
                                && accountRepository
                                                .findCustomerIdByAccountId(accountId)
                                                .map(customerId::equals)
                                                .orElse(false);

                if (!owned) {

                        throw new AccessDeniedException(
                                        "You do not have permission to access this account");
                }
        }

        private User requireInitiatingUser(
                        FinovaUserPrincipal principal) {

                User user = userRepository
                                .findByIdForUpdate(principal.getUserId())
                                .orElseThrow(() -> new AccessDeniedException(
                                                "Authenticated user not found"));

                if (!user.isEnabled()
                                || !user.isAccountNonLocked()
                                || user.getCustomer() == null
                                || !principal.getCustomerId().equals(
                                                user.getCustomer().getId())) {

                        throw new AccessDeniedException(
                                        "Customer access is required");
                }

                return user;
        }
}
