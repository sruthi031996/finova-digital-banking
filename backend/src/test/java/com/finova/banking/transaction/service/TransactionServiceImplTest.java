package com.finova.banking.transaction.service;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.DuplicateResourceException;
import com.finova.banking.common.exception.ResourceNotFoundException;

import com.finova.banking.security.entity.User;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import com.finova.banking.security.repository.UserRepository;
import com.finova.banking.security.service.CurrentUserService;
import org.springframework.security.access.AccessDeniedException;

import com.finova.banking.transaction.dto.*;
import com.finova.banking.transaction.entity.*;
import com.finova.banking.transaction.generator.TransactionReferenceGenerator;
import com.finova.banking.transaction.idempotency.TransactionRequestHasher;
import com.finova.banking.transaction.idempotency.TransactionIdempotencyService;
import com.finova.banking.transaction.mapper.TransactionMapper;
import com.finova.banking.transaction.repository.TransactionRepository;
import com.finova.banking.transaction.repository.TransactionEntryRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.finova.banking.event.service.OutboxEventService;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceImplTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionEntryRepository entryRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private TransactionReferenceGenerator referenceGenerator;

    @Mock
    private TransactionIdempotencyService idempotencyService;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxEventService outboxEventService;

    private User initiatingUser;

    private static final UUID USER_ID = UUID.fromString(
            "66666666-6666-6666-6666-666666666666");
    private static final UUID OTHER_CUSTOMER_ID = UUID.fromString(
            "77777777-7777-7777-7777-777777777777");

    private TransactionServiceImpl transactionService;

    private TransactionMapper mapper;

    private TransactionRequestHasher hasher;

    private Customer customer;

    private Account sourceAccount;

    private Account destinationAccount;

    private static final UUID CUSTOMER_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID SOURCE_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    private static final UUID DESTINATION_ID = UUID.fromString(
            "33333333-3333-3333-3333-333333333333");

    private static final UUID IDEMPOTENCY_KEY = UUID.fromString(
            "44444444-4444-4444-4444-444444444444");

    private static final UUID TRANSACTION_ID = UUID.fromString(
            "55555555-5555-5555-5555-555555555555");

    private static final String REFERENCE = "TXN100000000001";

    private static final Pageable PAGEABLE = PageRequest.of(0, 10);

    @BeforeEach
    void setUp() {

        mapper = new TransactionMapper();

        hasher = new TransactionRequestHasher();

        transactionService = new TransactionServiceImpl(
                transactionRepository,
                entryRepository,
                accountRepository,
                customerRepository,
                mapper,
                referenceGenerator,
                hasher,
                idempotencyService,
                currentUserService,
                userRepository,
                outboxEventService);

        customer = new Customer();
        customer.setId(CUSTOMER_ID);
        customer.setStatus(CustomerStatus.ACTIVE);

        initiatingUser = new User();
        initiatingUser.setId(USER_ID);
        initiatingUser.setCustomer(customer);
        initiatingUser.setEnabled(true);
        initiatingUser.setAccountNonLocked(true);

        FinovaUserPrincipal principal = mock(FinovaUserPrincipal.class);
        // Shared fixtures are optional for read-only and early-validation tests.
        lenient().when(principal.getUserId()).thenReturn(USER_ID);
        lenient().when(principal.getCustomerId()).thenReturn(CUSTOMER_ID);
        lenient().when(currentUserService.requireCustomer()).thenReturn(principal);
        lenient().when(userRepository.findByIdForUpdate(USER_ID))
                .thenReturn(Optional.of(initiatingUser));
        lenient().when(accountRepository.findCustomerIdByAccountId(SOURCE_ID))
                .thenReturn(Optional.of(CUSTOMER_ID));
        lenient().when(accountRepository.findCustomerIdByAccountId(DESTINATION_ID))
                .thenReturn(Optional.of(CUSTOMER_ID));

        sourceAccount = createAccount(
                SOURCE_ID,
                "100000000001",
                "1000.00",
                AccountType.CHECKING);

        destinationAccount = createAccount(
                DESTINATION_ID,
                "100000000002",
                "500.00",
                AccountType.SAVINGS);
    }

    // ==========================================
    // Deposit Tests
    // ==========================================

    @Test
    void shouldDepositMoneySuccessfully() {

        stubNewRequest();
        stubAccountLocks(sourceAccount);
        stubTransactionPersistence();
        stubSingleEntryPersistence();

        TransactionResponse response = transactionService.deposit(
                depositRequest("250.00"),
                IDEMPOTENCY_KEY);

        assertThat(response.transactionType())
                .isEqualTo(TransactionType.DEPOSIT);

        assertThat(response.status())
                .isEqualTo(TransactionStatus.COMPLETED);

        assertThat(response.referenceNumber())
                .isEqualTo(REFERENCE);

        assertThat(response.sourceAccountId())
                .isNull();

        assertThat(response.destinationAccountId())
                .isEqualTo(SOURCE_ID);

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("1250.00");

        assertThat(response.entries())
                .hasSize(1);

        TransactionEntryResponse entry = response.entries().getFirst();

        assertThat(entry.entryType())
                .isEqualTo(EntryType.CREDIT);

        assertThat(entry.balanceBefore())
                .isEqualByComparingTo("1000.00");

        assertThat(entry.balanceAfter())
                .isEqualByComparingTo("1250.00");

        verify(accountRepository)
                .saveAndFlush(sourceAccount);
        verify(outboxEventService).recordCompletedTransaction(argThat(t -> TRANSACTION_ID.equals(t.getId())));
    }

    @Test
    void shouldDepositIntoZeroBalanceAccount() {

        sourceAccount.setBalance(BigDecimal.ZERO);

        stubNewRequest();
        stubAccountLocks(sourceAccount);
        stubTransactionPersistence();
        stubSingleEntryPersistence();

        transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY);

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("100.00");
    }

    @Test
    void shouldRejectDepositIntoUnknownAccount() {

        when(accountRepository.findCustomerIdByAccountId(
                SOURCE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You do not have permission to access this account");

        verifyNoInteractions(idempotencyService);
        verifyNoInteractions(
                transactionRepository,
                entryRepository,
                referenceGenerator);
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = { "FROZEN", "CLOSED" })
    void shouldRejectDepositIntoNonactiveAccount(
            AccountStatus status) {

        sourceAccount.setStatus(status);

        stubNewRequest();
        stubAccountLocks(sourceAccount);

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Only active accounts can perform transactions");

        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest
    @EnumSource(value = CustomerStatus.class, names = { "INACTIVE", "SUSPENDED" })
    void shouldRejectDepositForNonactiveCustomer(
            CustomerStatus status) {

        customer.setStatus(status);

        stubNewRequest();

        when(accountRepository.findCustomerIdByAccountId(
                SOURCE_ID)).thenReturn(Optional.of(CUSTOMER_ID));

        when(customerRepository.findByIdForShare(
                CUSTOMER_ID)).thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Only active customers can perform transactions");

        verify(accountRepository, never())
                .findByIdForUpdate(any(UUID.class));

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectDepositCausingBalanceOverflow() {

        sourceAccount.setBalance(
                new BigDecimal("99999999999999999.99"));

        stubNewRequest();
        stubAccountLocks(sourceAccount);

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("0.01"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Resulting balance exceeds the maximum supported value");

        verifyNoInteractions(transactionRepository);
    }

    // ==========================================
    // Withdrawal Tests
    // ==========================================

    @Test
    void shouldWithdrawMoneySuccessfully() {

        stubNewRequest();
        stubAccountLocks(sourceAccount);
        stubTransactionPersistence();
        stubSingleEntryPersistence();

        TransactionResponse response = transactionService.withdraw(
                withdrawalRequest("200.00"),
                IDEMPOTENCY_KEY);

        assertThat(response.transactionType())
                .isEqualTo(TransactionType.WITHDRAWAL);

        assertThat(response.sourceAccountId())
                .isEqualTo(SOURCE_ID);

        assertThat(response.destinationAccountId())
                .isNull();

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("800.00");

        assertThat(response.entries())
                .hasSize(1);

        TransactionEntryResponse entry = response.entries().getFirst();

        assertThat(entry.entryType())
                .isEqualTo(EntryType.DEBIT);

        assertThat(entry.balanceBefore())
                .isEqualByComparingTo("1000.00");

        assertThat(entry.balanceAfter())
                .isEqualByComparingTo("800.00");
        verify(outboxEventService).recordCompletedTransaction(argThat(t -> TRANSACTION_ID.equals(t.getId())));
    }

    @Test
    void shouldAllowWithdrawalOfEntireBalance() {

        stubNewRequest();
        stubAccountLocks(sourceAccount);
        stubTransactionPersistence();
        stubSingleEntryPersistence();

        transactionService.withdraw(
                withdrawalRequest("1000.00"),
                IDEMPOTENCY_KEY);

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("0.00");
    }

    @Test
    void shouldRejectWithdrawalWithInsufficientFunds() {

        stubNewRequest();
        stubAccountLocks(sourceAccount);

        assertThatThrownBy(() -> transactionService.withdraw(
                withdrawalRequest("1000.01"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Insufficient funds");

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");

        verifyNoInteractions(transactionRepository);
        verifyNoInteractions(outboxEventService);
    }

    @Test
    void shouldRejectWithdrawalFromZeroBalanceAccount() {

        sourceAccount.setBalance(BigDecimal.ZERO);

        stubNewRequest();
        stubAccountLocks(sourceAccount);

        assertThatThrownBy(() -> transactionService.withdraw(
                withdrawalRequest("0.01"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Insufficient funds");
    }

    @Test
    void shouldRejectWithdrawalFromFrozenAccount() {

        sourceAccount.setStatus(AccountStatus.FROZEN);

        stubNewRequest();
        stubAccountLocks(sourceAccount);

        assertThatThrownBy(() -> transactionService.withdraw(
                withdrawalRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Only active accounts can perform transactions");
    }

    // ==========================================
    // Transfer Tests
    // ==========================================

    @Test
    void shouldTransferMoneySuccessfully() {

        stubNewRequest();
        stubAccountLocks(sourceAccount, destinationAccount);
        stubTransactionPersistence();
        stubMultipleEntryPersistence();

        TransactionResponse response = transactionService.transfer(
                transferRequest("300.00"),
                IDEMPOTENCY_KEY);

        assertThat(response.transactionType())
                .isEqualTo(TransactionType.TRANSFER);

        assertThat(response.sourceAccountId())
                .isEqualTo(SOURCE_ID);

        assertThat(response.destinationAccountId())
                .isEqualTo(DESTINATION_ID);

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("700.00");

        assertThat(destinationAccount.getBalance())
                .isEqualByComparingTo("800.00");

        assertThat(response.entries())
                .hasSize(2);

        assertThat(response.entries().get(0).entryType())
                .isEqualTo(EntryType.DEBIT);

        assertThat(response.entries().get(1).entryType())
                .isEqualTo(EntryType.CREDIT);

        assertThat(response.entries().get(0).balanceAfter())
                .isEqualByComparingTo("700.00");

        assertThat(response.entries().get(1).balanceAfter())
                .isEqualByComparingTo("800.00");

        assertThat(
                sourceAccount.getBalance().add(
                        destinationAccount.getBalance()))
                .isEqualByComparingTo("1500.00");
        verify(outboxEventService).recordCompletedTransaction(argThat(t -> TRANSACTION_ID.equals(t.getId())));
    }

    @Test
    void shouldRejectTransferToSameAccount() {

        TransferRequest request = new TransferRequest(
                SOURCE_ID,
                SOURCE_ID,
                new BigDecimal("100.00"),
                "Invalid transfer");

        assertThatThrownBy(() -> transactionService.transfer(
                request,
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Source and destination accounts must be different");

        verifyNoInteractions(
                idempotencyService,
                accountRepository);
    }

    @Test
    void shouldRejectTransferWithInsufficientFunds() {

        stubNewRequest();
        stubAccountLocks(sourceAccount, destinationAccount);

        assertThatThrownBy(() -> transactionService.transfer(
                transferRequest("1500.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Insufficient funds");

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");

        assertThat(destinationAccount.getBalance())
                .isEqualByComparingTo("500.00");

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectTransferToFrozenDestination() {

        destinationAccount.setStatus(AccountStatus.FROZEN);

        stubNewRequest();
        stubAccountLocks(sourceAccount, destinationAccount);

        assertThatThrownBy(() -> transactionService.transfer(
                transferRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Only active accounts can perform transactions");

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectTransferCausingDestinationOverflow() {

        destinationAccount.setBalance(
                new BigDecimal("99999999999999999.99"));

        stubNewRequest();
        stubAccountLocks(sourceAccount, destinationAccount);

        assertThatThrownBy(() -> transactionService.transfer(
                transferRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Resulting balance exceeds the maximum supported value");

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldAcquireLocksInConsistentOrder() {

        stubNewRequest();
        stubAccountLocks(sourceAccount, destinationAccount);
        stubTransactionPersistence();
        stubMultipleEntryPersistence();

        TransferRequest request = new TransferRequest(
                DESTINATION_ID,
                SOURCE_ID,
                new BigDecimal("100.00"),
                "Reverse transfer");

        transactionService.transfer(
                request,
                IDEMPOTENCY_KEY);

        InOrder order = inOrder(
                idempotencyService,
                customerRepository,
                accountRepository);

        order.verify(idempotencyService)
                .findExistingTransaction(
                        eq(USER_ID),
                eq(IDEMPOTENCY_KEY),
                        anyString());

        order.verify(customerRepository)
                .findByIdForShare(CUSTOMER_ID);

        order.verify(accountRepository)
                .findByIdForUpdate(SOURCE_ID);

        order.verify(accountRepository)
                .findByIdForUpdate(DESTINATION_ID);

        verify(customerRepository, times(1))
                .findByIdForShare(CUSTOMER_ID);
    }

    // ==========================================
    // Idempotency Tests
    // ==========================================

    @Test
    void shouldReturnOriginalDepositForRetry() {

        DepositRequest request = depositRequest("100.00");

        Transaction transaction = mapper.toDepositEntity(
                request,
                sourceAccount,
                REFERENCE,
                IDEMPOTENCY_KEY,
                hasher.hashDeposit(request));

        transaction.setId(TRANSACTION_ID);

        TransactionEntry entry = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                new BigDecimal("1000.00"),
                new BigDecimal("1100.00"));

        entry.setId(UUID.randomUUID());

        stubReplay(transaction, List.of(entry));

        TransactionResponse response = transactionService.deposit(
                request,
                IDEMPOTENCY_KEY);

        assertThat(response.id())
                .isEqualTo(TRANSACTION_ID);

        assertThat(response.entries().getFirst().balanceAfter())
                .isEqualByComparingTo("1100.00");

        verifyNoInteractions(
                customerRepository,
                transactionRepository,
                referenceGenerator);
        verify(accountRepository, never()).findByIdForUpdate(any(UUID.class));
        verify(accountRepository, never()).saveAndFlush(any(Account.class));
        verifyNoInteractions(outboxEventService);
    }

    @Test
    void shouldReturnOriginalWithdrawalForRetry() {

        WithdrawalRequest request = withdrawalRequest("100.00");

        Transaction transaction = mapper.toWithdrawalEntity(
                request,
                sourceAccount,
                REFERENCE,
                IDEMPOTENCY_KEY,
                hasher.hashWithdrawal(request));

        transaction.setId(TRANSACTION_ID);

        TransactionEntry entry = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                new BigDecimal("1000.00"),
                new BigDecimal("900.00"));

        stubReplay(transaction, List.of(entry));

        TransactionResponse response = transactionService.withdraw(
                request,
                IDEMPOTENCY_KEY);

        assertThat(response.id())
                .isEqualTo(TRANSACTION_ID);

        verifyNoInteractions(
                transactionRepository,
                referenceGenerator);
        verify(accountRepository, never()).findByIdForUpdate(any(UUID.class));
        verify(accountRepository, never()).saveAndFlush(any(Account.class));
        verifyNoInteractions(outboxEventService);
    }

    @Test
    void shouldReturnOriginalTransferForRetry() {

        TransferRequest request = transferRequest("100.00");

        Transaction transaction = mapper.toTransferEntity(
                request,
                sourceAccount,
                destinationAccount,
                REFERENCE,
                IDEMPOTENCY_KEY,
                hasher.hashTransfer(request));

        transaction.setId(TRANSACTION_ID);

        TransactionEntry debit = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                new BigDecimal("1000.00"),
                new BigDecimal("900.00"));

        TransactionEntry credit = mapper.toEntryEntity(
                transaction,
                destinationAccount,
                EntryType.CREDIT,
                new BigDecimal("500.00"),
                new BigDecimal("600.00"));

        stubReplay(
                transaction,
                List.of(debit, credit));

        TransactionResponse response = transactionService.transfer(
                request,
                IDEMPOTENCY_KEY);

        assertThat(response.id())
                .isEqualTo(TRANSACTION_ID);

        assertThat(response.entries())
                .hasSize(2);

        verifyNoInteractions(
                transactionRepository,
                referenceGenerator);
        verify(accountRepository, never()).findByIdForUpdate(any(UUID.class));
        verify(accountRepository, never()).saveAndFlush(any(Account.class));
        verifyNoInteractions(outboxEventService);
    }

    @Test
    void shouldRejectConflictingIdempotencyRequest() {

        when(idempotencyService.findExistingTransaction(
                eq(USER_ID),
                eq(IDEMPOTENCY_KEY),
                anyString())).thenThrow(
                        new DuplicateResourceException(
                                "Idempotency key has already been used with a different request"));

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("200.00"),
                IDEMPOTENCY_KEY)).isInstanceOf(DuplicateResourceException.class);

        verifyNoInteractions(
                transactionRepository,
                referenceGenerator);
        verify(accountRepository, never()).findByIdForUpdate(any(UUID.class));
        verify(accountRepository, never()).saveAndFlush(any(Account.class));
    }

    // ==========================================
    // Request Validation Tests
    // ==========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "0",
            "0.00",
            "-1",
            "-100.00",
            "0.001",
            "100.999",
            "100000000000000000.00"
    })
    void shouldRejectInvalidDepositAmounts(
            String amount) {

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest(amount),
                IDEMPOTENCY_KEY)).isInstanceOf(BusinessRuleException.class);

        verifyNoInteractions(
                idempotencyService,
                accountRepository,
                transactionRepository);
    }

    @Test
    void shouldRejectNullAmount() {

        DepositRequest request = new DepositRequest(
                SOURCE_ID,
                null,
                "Invalid deposit");

        assertThatThrownBy(() -> transactionService.deposit(
                request,
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Amount is required");
    }

    @Test
    void shouldRejectNullAccountId() {

        DepositRequest request = new DepositRequest(
                null,
                new BigDecimal("100.00"),
                "Invalid deposit");

        assertThatThrownBy(() -> transactionService.deposit(
                request,
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Account ID is required");
    }

    @Test
    void shouldRejectDescriptionExceedingMaximumLength() {

        DepositRequest request = new DepositRequest(
                SOURCE_ID,
                new BigDecimal("100.00"),
                "a".repeat(256));

        assertThatThrownBy(() -> transactionService.deposit(
                request,
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Description must not exceed 255 characters");
    }

    @Test
    void shouldRejectUnsupportedCurrency() {

        sourceAccount.setCurrency("EUR");

        stubNewRequest();
        stubAccountLocks(sourceAccount);

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Only USD transactions are supported");
    }

    @Test
    void shouldRejectMissingCustomerDuringLocking() {

        stubNewRequest();

        when(accountRepository.findCustomerIdByAccountId(
                SOURCE_ID)).thenReturn(Optional.of(CUSTOMER_ID));

        when(customerRepository.findByIdForShare(
                CUSTOMER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Customer not found");
    }

    // ==========================================
    // Transaction Retrieval Tests
    // ==========================================

    @Test
    void shouldRetrieveTransactionById() {

        Transaction transaction = createExistingTransaction();

        TransactionEntry entry = createExistingEntry(transaction);

        when(transactionRepository.findById(
                TRANSACTION_ID)).thenReturn(Optional.of(transaction));

        when(entryRepository
                .findByTransaction_IdOrderByEntryTypeDesc(
                        TRANSACTION_ID))
                .thenReturn(List.of(entry));

        TransactionResponse response = transactionService.getTransactionById(
                TRANSACTION_ID);

        assertThat(response.id())
                .isEqualTo(TRANSACTION_ID);

        assertThat(response.entries())
                .hasSize(1);
    }

    @Test
    void shouldRejectUnknownTransactionId() {

        when(transactionRepository.findById(
                TRANSACTION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getTransactionById(
                TRANSACTION_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Transaction not found");
    }

    @Test
    void shouldRetrieveTransactionByReference() {

        Transaction transaction = createExistingTransaction();

        when(transactionRepository.findByReferenceNumber(
                REFERENCE)).thenReturn(Optional.of(transaction));

        when(entryRepository
                .findByTransaction_IdOrderByEntryTypeDesc(
                        TRANSACTION_ID))
                .thenReturn(
                        List.of(createExistingEntry(transaction)));

        TransactionResponse response = transactionService.getTransactionByReference(
                REFERENCE);

        assertThat(response.referenceNumber())
                .isEqualTo(REFERENCE);
    }

    @Test
    void shouldRejectInvalidReferenceNumber() {

        assertThatThrownBy(() -> transactionService.getTransactionByReference(
                "INVALID"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Invalid transaction reference number");

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectUnknownReferenceNumber() {

        when(transactionRepository.findByReferenceNumber(
                REFERENCE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getTransactionByReference(
                REFERENCE))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Transaction not found");
    }

    // ==========================================
    // Transaction History Tests
    // ==========================================

    @Test
    void shouldRetrieveAccountHistory() {

        Instant start = Instant.parse("2026-01-01T00:00:00Z");

        Instant end = Instant.parse("2027-01-01T00:00:00Z");

        Transaction transaction = createExistingTransaction();

        TransactionEntry entry = createExistingEntry(transaction);

        when(accountRepository.existsById(
                SOURCE_ID)).thenReturn(true);

        when(entryRepository.findAccountHistory(
                SOURCE_ID,
                start,
                end,
                TransactionType.DEPOSIT,
                PAGEABLE)).thenReturn(
                        new PageImpl<>(List.of(entry)));

        Page<TransactionHistoryResponse> response = transactionService.getAccountHistory(
                SOURCE_ID,
                start,
                end,
                TransactionType.DEPOSIT,
                PAGEABLE);

        assertThat(response.getTotalElements())
                .isEqualTo(1);

        assertThat(response.getContent().getFirst()
                .transactionId())
                .isEqualTo(TRANSACTION_ID);
    }

    @Test
    void shouldReturnEmptyHistoryWithDefaultDates() {

        when(accountRepository.existsById(
                SOURCE_ID)).thenReturn(true);

        when(entryRepository.findAccountHistory(
                SOURCE_ID,
                Instant.parse("1900-01-01T00:00:00Z"),
                Instant.parse("9999-12-31T00:00:00Z"),
                null,
                PAGEABLE)).thenReturn(Page.empty(PAGEABLE));

        Page<TransactionHistoryResponse> response = transactionService.getAccountHistory(
                SOURCE_ID,
                null,
                null,
                null,
                PAGEABLE);

        assertThat(response.isEmpty())
                .isTrue();
    }

    @Test
    void shouldRejectHistoryForUnknownAccount() {

        when(accountRepository.existsById(
                SOURCE_ID)).thenReturn(false);

        assertThatThrownBy(() -> transactionService.getAccountHistory(
                SOURCE_ID,
                null,
                null,
                null,
                PAGEABLE))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found");
    }

    @Test
    void shouldRejectInvalidHistoryDateRange() {

        when(accountRepository.existsById(
                SOURCE_ID)).thenReturn(true);

        Instant date = Instant.parse("2026-12-01T00:00:00Z");

        assertThatThrownBy(() -> transactionService.getAccountHistory(
                SOURCE_ID,
                date,
                date,
                null,
                PAGEABLE))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Start date must be before end date");

        verifyNoInteractions(entryRepository);
    }

    // ==========================================
    // Persistence Failure Tests
    // ==========================================

    @Test
    void shouldPropagateTransactionPersistenceFailure() {

        stubNewRequest();
        stubAccountLocks(sourceAccount);

        when(referenceGenerator.generateReferenceNumber())
                .thenReturn(REFERENCE);

        when(transactionRepository.saveAndFlush(
                any(Transaction.class))).thenThrow(
                        new DataIntegrityViolationException(
                                "Transaction persistence failed"));

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY)).isInstanceOf(
                        DataIntegrityViolationException.class);

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");

        verify(accountRepository, never())
                .saveAndFlush(any(Account.class));

        verifyNoInteractions(entryRepository);
    }

    @Test
    void shouldPropagateEntryPersistenceFailure() {

        stubNewRequest();
        stubAccountLocks(sourceAccount);
        stubTransactionPersistence();

        when(entryRepository.saveAndFlush(
                any(TransactionEntry.class))).thenThrow(
                        new DataIntegrityViolationException(
                                "Entry persistence failed"));

        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"),
                IDEMPOTENCY_KEY)).isInstanceOf(
                        DataIntegrityViolationException.class);

        verify(accountRepository)
                .saveAndFlush(sourceAccount);
        verifyNoInteractions(outboxEventService);
    }

    // ==========================================
    // Ownership and authentication tests
    // ==========================================

    @Test
    void shouldRejectDepositIntoAnotherCustomersAccount() {
        when(accountRepository.findCustomerIdByAccountId(SOURCE_ID))
                .thenReturn(Optional.of(OTHER_CUSTOMER_ID));
        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    @Test
    void shouldRejectWithdrawalFromAnotherCustomersAccount() {
        when(accountRepository.findCustomerIdByAccountId(SOURCE_ID))
                .thenReturn(Optional.of(OTHER_CUSTOMER_ID));
        assertThatThrownBy(() -> transactionService.withdraw(
                withdrawalRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    @Test
    void shouldRejectTransferFromAnotherCustomersAccount() {
        when(accountRepository.findCustomerIdByAccountId(SOURCE_ID))
                .thenReturn(Optional.of(OTHER_CUSTOMER_ID));
        assertThatThrownBy(() -> transactionService.transfer(
                transferRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    @Test
    void shouldRejectTransferToAnotherCustomersAccount() {
        when(accountRepository.findCustomerIdByAccountId(DESTINATION_ID))
                .thenReturn(Optional.of(OTHER_CUSTOMER_ID));
        assertThatThrownBy(() -> transactionService.transfer(
                transferRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    @Test
    void shouldRejectDisabledInitiatingUser() {
        initiatingUser.setEnabled(false);
        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    @Test
    void shouldRejectLockedInitiatingUser() {
        initiatingUser.setAccountNonLocked(false);
        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    @Test
    void shouldRejectMissingInitiatingUser() {
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    @Test
    void shouldRejectUnauthenticatedFinancialOperation() {
        when(currentUserService.requireCustomer())
                .thenThrow(new AccessDeniedException("Authentication required"));
        assertThatThrownBy(() -> transactionService.deposit(
                depositRequest("100.00"), IDEMPOTENCY_KEY))
                .isInstanceOf(AccessDeniedException.class);
        assertNoFinancialWrites();
    }

    private void assertNoFinancialWrites() {
        verifyNoInteractions(idempotencyService, transactionRepository,
                entryRepository, referenceGenerator);
        verify(accountRepository, never()).saveAndFlush(any(Account.class));
        assertThat(sourceAccount.getBalance()).isEqualByComparingTo("1000.00");
        assertThat(destinationAccount.getBalance()).isEqualByComparingTo("500.00");
    }

    // ==========================================
    // Test Helper Methods
    // ==========================================

    private Account createAccount(
            UUID id,
            String accountNumber,
            String balance,
            AccountType accountType) {

        Account account = new Account();

        account.setId(id);
        account.setCustomer(customer);
        account.setAccountNumber(accountNumber);
        account.setAccountType(accountType);
        account.setBalance(new BigDecimal(balance));
        account.setCurrency("USD");
        account.setStatus(AccountStatus.ACTIVE);
        account.setVersion(0L);

        return account;
    }

    private DepositRequest depositRequest(
            String amount) {

        return new DepositRequest(
                SOURCE_ID,
                new BigDecimal(amount),
                "Test deposit");
    }

    private WithdrawalRequest withdrawalRequest(
            String amount) {

        return new WithdrawalRequest(
                SOURCE_ID,
                new BigDecimal(amount),
                "Test withdrawal");
    }

    private TransferRequest transferRequest(
            String amount) {

        return new TransferRequest(
                SOURCE_ID,
                DESTINATION_ID,
                new BigDecimal(amount),
                "Test transfer");
    }

    private void stubNewRequest() {

        when(idempotencyService.findExistingTransaction(
                eq(USER_ID),
                eq(IDEMPOTENCY_KEY),
                anyString())).thenReturn(Optional.empty());
    }

    private void stubAccountLocks(
            Account... accounts) {

        when(customerRepository.findByIdForShare(
                CUSTOMER_ID)).thenReturn(Optional.of(customer));

        for (Account account : accounts) {

            when(accountRepository.findCustomerIdByAccountId(
                    account.getId())).thenReturn(Optional.of(CUSTOMER_ID));

            when(accountRepository.findByIdForUpdate(
                    account.getId())).thenReturn(Optional.of(account));
        }
    }

    private void stubTransactionPersistence() {

        when(referenceGenerator.generateReferenceNumber())
                .thenReturn(REFERENCE);

        when(transactionRepository.saveAndFlush(
                any(Transaction.class))).thenAnswer(invocation -> {

                    Transaction transaction = invocation.getArgument(0);

                    assertThat(transaction.getInitiatedByUser()).isSameAs(initiatingUser);
                    transaction.setId(TRANSACTION_ID);

                    return transaction;
                });
    }

    private void stubSingleEntryPersistence() {

        when(entryRepository.saveAndFlush(
                any(TransactionEntry.class))).thenAnswer(invocation -> {

                    TransactionEntry entry = invocation.getArgument(0);

                    entry.setId(UUID.randomUUID());

                    return entry;
                });
    }

    private void stubMultipleEntryPersistence() {

        when(entryRepository.saveAllAndFlush(
                any())).thenAnswer(invocation -> {

                    List<TransactionEntry> entries = invocation.getArgument(0);

                    entries.forEach(entry -> entry.setId(UUID.randomUUID()));

                    return entries;
                });
    }

    private void stubReplay(
            Transaction transaction,
            List<TransactionEntry> entries) {

        transaction.setInitiatedByUser(initiatingUser);
        when(idempotencyService.findExistingTransaction(
                eq(USER_ID),
                eq(IDEMPOTENCY_KEY),
                eq(transaction.getRequestHash()))).thenReturn(Optional.of(transaction));

        when(entryRepository
                .findByTransaction_IdOrderByEntryTypeDesc(
                        transaction.getId()))
                .thenReturn(entries);
    }

    private Transaction createExistingTransaction() {

        DepositRequest request = depositRequest("100.00");

        Transaction transaction = mapper.toDepositEntity(
                request,
                sourceAccount,
                REFERENCE,
                IDEMPOTENCY_KEY,
                hasher.hashDeposit(request));

        transaction.setId(TRANSACTION_ID);

        return transaction;
    }

    private TransactionEntry createExistingEntry(
            Transaction transaction) {

        TransactionEntry entry = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                new BigDecimal("1000.00"),
                new BigDecimal("1100.00"));

        entry.setId(UUID.randomUUID());

        return entry;
    }
}
