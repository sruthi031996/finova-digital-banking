package com.finova.banking.transaction.mapper;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountType;

import com.finova.banking.transaction.dto.*;
import com.finova.banking.transaction.entity.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionMapperTest {

    private TransactionMapper mapper;

    private Account sourceAccount;
    private Account destinationAccount;

    private static final UUID SOURCE_ACCOUNT_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID DESTINATION_ACCOUNT_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    private static final UUID TRANSACTION_ID = UUID.fromString(
            "33333333-3333-3333-3333-333333333333");

    private static final UUID ENTRY_ID = UUID.fromString(
            "44444444-4444-4444-4444-444444444444");

    private static final UUID IDEMPOTENCY_KEY = UUID.fromString(
            "55555555-5555-5555-5555-555555555555");

    private static final String REFERENCE_NUMBER = "TXN100000000001";

    private static final String REQUEST_HASH = "a".repeat(64);

    private static final BigDecimal AMOUNT = new BigDecimal("250.00");

    private static final Instant CREATED_AT = Instant.parse("2026-12-04T16:00:00Z");

    @BeforeEach
    void setUp() {

        mapper = new TransactionMapper();

        sourceAccount = createAccount(
                SOURCE_ACCOUNT_ID,
                "100000000001",
                AccountType.CHECKING);

        destinationAccount = createAccount(
                DESTINATION_ACCOUNT_ID,
                "100000000002",
                AccountType.SAVINGS);
    }

    // ==========================================
    // Deposit Mapping
    // ==========================================

    @Test
    void shouldMapDepositRequestToEntity() {

        DepositRequest request = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                AMOUNT,
                "Initial deposit");

        Transaction transaction = mapper.toDepositEntity(
                request,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(transaction.getTransactionType())
                .isEqualTo(TransactionType.DEPOSIT);

        assertThat(transaction.getSourceAccount())
                .isNull();

        assertThat(transaction.getDestinationAccount())
                .isSameAs(destinationAccount);

        assertThat(transaction.getAmount())
                .isEqualTo(AMOUNT);

        assertThat(transaction.getDescription())
                .isEqualTo("Initial deposit");

        assertThat(transaction.getReferenceNumber())
                .isEqualTo(REFERENCE_NUMBER);

        assertThat(transaction.getIdempotencyKey())
                .isEqualTo(IDEMPOTENCY_KEY);

        assertThat(transaction.getRequestHash())
                .isEqualTo(REQUEST_HASH);
    }

    // ==========================================
    // Withdrawal Mapping
    // ==========================================

    @Test
    void shouldMapWithdrawalRequestToEntity() {

        WithdrawalRequest request = new WithdrawalRequest(
                SOURCE_ACCOUNT_ID,
                AMOUNT,
                "Cash withdrawal");

        Transaction transaction = mapper.toWithdrawalEntity(
                request,
                sourceAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(transaction.getTransactionType())
                .isEqualTo(TransactionType.WITHDRAWAL);

        assertThat(transaction.getSourceAccount())
                .isSameAs(sourceAccount);

        assertThat(transaction.getDestinationAccount())
                .isNull();

        assertThat(transaction.getAmount())
                .isEqualTo(AMOUNT);

        assertThat(transaction.getDescription())
                .isEqualTo("Cash withdrawal");
    }

    // ==========================================
    // Transfer Mapping
    // ==========================================

    @Test
    void shouldMapTransferRequestToEntity() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                AMOUNT,
                "Transfer to savings");

        Transaction transaction = mapper.toTransferEntity(
                request,
                sourceAccount,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(transaction.getTransactionType())
                .isEqualTo(TransactionType.TRANSFER);

        assertThat(transaction.getSourceAccount())
                .isSameAs(sourceAccount);

        assertThat(transaction.getDestinationAccount())
                .isSameAs(destinationAccount);

        assertThat(transaction.getAmount())
                .isEqualTo(AMOUNT);

        assertThat(transaction.getDescription())
                .isEqualTo("Transfer to savings");

        assertThat(transaction.getIdempotencyKey())
                .isEqualTo(IDEMPOTENCY_KEY);

        assertThat(transaction.getRequestHash())
                .isEqualTo(REQUEST_HASH);
    }

    // ==========================================
    // Default Values and Monetary Precision
    // ==========================================



    @ParameterizedTest
    @ValueSource(strings = {
            "250",
            "250.0",
            "250.00"
    })
    void shouldNormalizeAmountToTwoDecimalPlaces(
            String amount) {

        DepositRequest request = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                new BigDecimal(amount),
                null);

        Transaction transaction = mapper.toDepositEntity(
                request,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(transaction.getAmount())
                .isEqualTo(new BigDecimal("250.00"));

        assertThat(transaction.getAmount().scale())
                .isEqualTo(2);
    }

    @Test
    void shouldNotSilentlyRoundAmount() {

        DepositRequest request = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("250.999"),
                null);

        assertThatThrownBy(() -> mapper.toDepositEntity(
                request,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH)).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void shouldPreserveNullDescription() {

        DepositRequest request = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                AMOUNT,
                null);

        Transaction transaction = mapper.toDepositEntity(
                request,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(transaction.getDescription())
                .isNull();
    }

    @Test
    void shouldPreserveEmptyDescription() {

        DepositRequest request = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                AMOUNT,
                "");

        Transaction transaction = mapper.toDepositEntity(
                request,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(transaction.getDescription())
                .isEmpty();
    }

    // ==========================================
    // Transaction Entry Mapping
    // ==========================================

    @Test
    void shouldMapCreditEntry() {

        Transaction transaction = createMappedDeposit();

        TransactionEntry entry = mapper.toEntryEntity(
                transaction,
                destinationAccount,
                EntryType.CREDIT,
                new BigDecimal("500.00"),
                new BigDecimal("750.00"));

        assertThat(entry.getTransaction())
                .isSameAs(transaction);

        assertThat(entry.getAccount())
                .isSameAs(destinationAccount);

        assertThat(entry.getEntryType())
                .isEqualTo(EntryType.CREDIT);

        assertThat(entry.getAmount())
                .isEqualTo(AMOUNT);

        assertThat(entry.getBalanceBefore())
                .isEqualByComparingTo("500.00");

        assertThat(entry.getBalanceAfter())
                .isEqualByComparingTo("750.00");

        assertThat(entry.getId())
                .isNull();
    }

    @Test
    void shouldMapDebitEntry() {

        Transaction transaction = createMappedTransfer();

        TransactionEntry entry = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                new BigDecimal("1000.00"),
                new BigDecimal("750.00"));

        assertThat(entry.getEntryType())
                .isEqualTo(EntryType.DEBIT);

        assertThat(entry.getAccount())
                .isSameAs(sourceAccount);

        assertThat(entry.getAmount())
                .isEqualTo(AMOUNT);

        assertThat(entry.getBalanceBefore())
                .isEqualByComparingTo("1000.00");

        assertThat(entry.getBalanceAfter())
                .isEqualByComparingTo("750.00");
    }

    @Test
    void shouldUseTransactionTimestampForEntries() {

        Transaction transaction = createMappedTransfer();

        TransactionEntry debit = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                new BigDecimal("1000.00"),
                new BigDecimal("750.00"));

        TransactionEntry credit = mapper.toEntryEntity(
                transaction,
                destinationAccount,
                EntryType.CREDIT,
                new BigDecimal("500.00"),
                new BigDecimal("750.00"));

        assertThat(debit.getCreatedAt())
                .isEqualTo(transaction.getCreatedAt());

        assertThat(credit.getCreatedAt())
                .isEqualTo(transaction.getCreatedAt());

        assertThat(debit.getCreatedAt())
                .isEqualTo(credit.getCreatedAt());
    }

    @Test
    void shouldNotModifyAccountBalancesDuringMapping() {

        sourceAccount.setBalance(
                new BigDecimal("1000.00"));

        destinationAccount.setBalance(
                new BigDecimal("500.00"));

        Transaction transaction = createMappedTransfer();

        mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                new BigDecimal("1000.00"),
                new BigDecimal("750.00"));

        mapper.toEntryEntity(
                transaction,
                destinationAccount,
                EntryType.CREDIT,
                new BigDecimal("500.00"),
                new BigDecimal("750.00"));

        assertThat(sourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");

        assertThat(destinationAccount.getBalance())
                .isEqualByComparingTo("500.00");
    }

    // ==========================================
    // Transaction Response Mapping
    // ==========================================

    @Test
    void shouldMapDepositResponse() {

        Transaction transaction = createMappedDeposit();

        TransactionEntry credit = mapper.toEntryEntity(
                transaction,
                destinationAccount,
                EntryType.CREDIT,
                new BigDecimal("500.00"),
                new BigDecimal("750.00"));

        TransactionResponse response = mapper.toResponse(
                transaction,
                List.of(credit));

        assertThat(response.id())
                .isEqualTo(TRANSACTION_ID);

        assertThat(response.referenceNumber())
                .isEqualTo(REFERENCE_NUMBER);

        assertThat(response.transactionType())
                .isEqualTo(TransactionType.DEPOSIT);

        assertThat(response.sourceAccountId())
                .isNull();

        assertThat(response.destinationAccountId())
                .isEqualTo(DESTINATION_ACCOUNT_ID);

        assertThat(response.amount())
                .isEqualTo(AMOUNT);

        assertThat(response.currency())
                .isEqualTo("USD");

        assertThat(response.status())
                .isEqualTo(TransactionStatus.COMPLETED);

        assertThat(response.description())
                .isEqualTo("Test deposit");

        assertThat(response.createdAt())
                .isEqualTo(CREATED_AT);

        assertThat(response.entries())
                .hasSize(1);

        assertThat(response.entries().getFirst().entryType())
                .isEqualTo(EntryType.CREDIT);
    }

    @Test
    void shouldMapWithdrawalResponse() {

        WithdrawalRequest request = new WithdrawalRequest(
                SOURCE_ACCOUNT_ID,
                AMOUNT,
                "Test withdrawal");

        Transaction transaction = mapper.toWithdrawalEntity(
                request,
                sourceAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        TransactionEntry debit = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                new BigDecimal("1000.00"),
                new BigDecimal("750.00"));

        TransactionResponse response = mapper.toResponse(
                transaction,
                List.of(debit));

        assertThat(response.transactionType())
                .isEqualTo(TransactionType.WITHDRAWAL);

        assertThat(response.sourceAccountId())
                .isEqualTo(SOURCE_ACCOUNT_ID);

        assertThat(response.destinationAccountId())
                .isNull();

        assertThat(response.entries())
                .hasSize(1);

        assertThat(response.entries().getFirst().entryType())
                .isEqualTo(EntryType.DEBIT);
    }

    @Test
    void shouldMapTransferResponseWithBothEntries() {

        Transaction transaction = createMappedTransfer();

        TransactionEntry debit = mapper.toEntryEntity(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                new BigDecimal("1000.00"),
                new BigDecimal("750.00"));

        TransactionEntry credit = mapper.toEntryEntity(
                transaction,
                destinationAccount,
                EntryType.CREDIT,
                new BigDecimal("500.00"),
                new BigDecimal("750.00"));

        TransactionResponse response = mapper.toResponse(
                transaction,
                List.of(debit, credit));

        assertThat(response.transactionType())
                .isEqualTo(TransactionType.TRANSFER);

        assertThat(response.sourceAccountId())
                .isEqualTo(SOURCE_ACCOUNT_ID);

        assertThat(response.destinationAccountId())
                .isEqualTo(DESTINATION_ACCOUNT_ID);

        assertThat(response.entries())
                .hasSize(2);

        assertThat(response.entries())
                .extracting(TransactionEntryResponse::entryType)
                .containsExactly(
                        EntryType.DEBIT,
                        EntryType.CREDIT);
    }

    @Test
    void shouldMapEmptyEntryList() {

        Transaction transaction = createMappedDeposit();

        TransactionResponse response = mapper.toResponse(
                transaction,
                List.of());

        assertThat(response.entries())
                .isEmpty();
    }

    // ==========================================
    // Entry Response Mapping
    // ==========================================

    @Test
    void shouldSetDefaultTransactionValues() {

        DepositRequest request = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                AMOUNT,
                "Test deposit");

        Transaction transaction = mapper.toDepositEntity(
                request,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(transaction.getCurrency())
                .isEqualTo("USD");

        assertThat(transaction.getStatus())
                .isEqualTo(TransactionStatus.COMPLETED);

        assertThat(transaction.getCreatedAt())
                .isNotNull();

        assertThat(transaction.getId())
                .isNull();
    }

    // ==========================================
    // Helper Methods
    // ==========================================

    private Account createAccount(
            UUID id,
            String accountNumber,
            AccountType accountType) {

        Account account = new Account();

        account.setId(id);
        account.setAccountNumber(accountNumber);
        account.setAccountType(accountType);

        return account;
    }

    private Transaction createMappedDeposit() {

        DepositRequest request = new DepositRequest(
                DESTINATION_ACCOUNT_ID,
                AMOUNT,
                "Test deposit");

        Transaction transaction = mapper.toDepositEntity(
                request,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        transaction.setId(TRANSACTION_ID);
        transaction.setCreatedAt(CREATED_AT);

        return transaction;
    }

    private Transaction createMappedTransfer() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                AMOUNT,
                "Test transfer");

        Transaction transaction = mapper.toTransferEntity(
                request,
                sourceAccount,
                destinationAccount,
                REFERENCE_NUMBER,
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        transaction.setId(TRANSACTION_ID);
        transaction.setCreatedAt(CREATED_AT);

        return transaction;
    }
}