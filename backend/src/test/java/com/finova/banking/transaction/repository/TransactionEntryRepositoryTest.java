package com.finova.banking.transaction.repository;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.account.repository.AccountRepository;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.repository.CustomerRepository;
import com.finova.banking.transaction.entity.EntryType;
import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.entity.TransactionEntry;
import com.finova.banking.transaction.entity.TransactionType;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TransactionEntryRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private TransactionEntryRepository entryRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Account sourceAccount;
    private Account destinationAccount;

    private static final Instant START_DATE = Instant.parse("2026-01-01T00:00:00Z");

    private static final Instant END_DATE = Instant.parse("2026-02-01T00:00:00Z");

    @BeforeEach
    void setUp() {

        Customer customer = new Customer();

        customer.setFirstName("James");
        customer.setLastName("Wilson");
        customer.setEmail("james@example.com");
        customer.setPhoneNumber("+15550101234");
        customer.setDateOfBirth(
                LocalDate.of(1995, 5, 15));

        customer = customerRepository.saveAndFlush(customer);

        sourceAccount = createAccount(
                customer,
                "100000000001",
                AccountType.CHECKING);

        destinationAccount = createAccount(
                customer,
                "100000000002",
                AccountType.SAVINGS);
    }

    // ==========================================
    // Entry Persistence
    // ==========================================

    @Test
    void shouldSaveCreditEntry() {

        Transaction transaction = createDeposit(
                "TXN100000000001",
                destinationAccount);

        TransactionEntry entry = createEntry(
                transaction,
                destinationAccount,
                EntryType.CREDIT,
                "500.00",
                "750.00");

        TransactionEntry saved = entryRepository.saveAndFlush(entry);

        entityManager.clear();

        TransactionEntry retrieved = entryRepository
                .findById(saved.getId())
                .orElseThrow();

        assertThat(retrieved.getId()).isNotNull();

        assertThat(retrieved.getEntryType())
                .isEqualTo(EntryType.CREDIT);

        assertThat(retrieved.getAmount())
                .isEqualByComparingTo("250.00");

        assertThat(retrieved.getBalanceBefore())
                .isEqualByComparingTo("500.00");

        assertThat(retrieved.getBalanceAfter())
                .isEqualByComparingTo("750.00");

        assertThat(retrieved.getAccount().getId())
                .isEqualTo(destinationAccount.getId());

        assertThat(retrieved.getTransaction().getId())
                .isEqualTo(transaction.getId());

        assertThat(retrieved.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldSaveDebitEntry() {

        Transaction transaction = createWithdrawal("TXN100000000001");

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                "1000.00",
                "750.00");

        TransactionEntry saved = entryRepository.saveAndFlush(entry);

        entityManager.clear();

        TransactionEntry retrieved = entryRepository
                .findById(saved.getId())
                .orElseThrow();

        assertThat(retrieved.getEntryType())
                .isEqualTo(EntryType.DEBIT);

        assertThat(retrieved.getBalanceAfter())
                .isEqualByComparingTo("750.00");
    }

    @Test
    void shouldSaveBothTransferEntries() {

        Transaction transaction = createTransfer("TXN100000000001");

        saveTransferEntries(transaction);

        List<TransactionEntry> entries = entryRepository
                .findByTransaction_IdOrderByEntryTypeDesc(
                        transaction.getId());

        assertThat(entries).hasSize(2);

        assertThat(entries)
                .extracting(TransactionEntry::getEntryType)
                .containsExactly(
                        EntryType.DEBIT,
                        EntryType.CREDIT);

        assertThat(entries)
                .extracting(entry -> entry.getAccount().getId())
                .containsExactlyInAnyOrder(
                        sourceAccount.getId(),
                        destinationAccount.getId());
    }

    // ==========================================
    // Repository Queries
    // ==========================================

    @Test
    void shouldFindEntryByTransactionAndAccount() {

        Transaction transaction = createTransfer("TXN100000000001");

        saveTransferEntries(transaction);

        assertThat(
                entryRepository.findByTransaction_IdAndAccount_Id(
                        transaction.getId(),
                        sourceAccount.getId()))
                .isPresent()
                .get()
                .extracting(TransactionEntry::getEntryType)
                .isEqualTo(EntryType.DEBIT);
    }

    @Test
    void shouldReturnEmptyForUnknownEntry() {

        assertThat(
                entryRepository.findByTransaction_IdAndAccount_Id(
                        UUID.randomUUID(),
                        sourceAccount.getId()))
                .isEmpty();
    }

    @Test
    void shouldCountEntriesByTransaction() {

        Transaction transaction = createTransfer("TXN100000000001");

        saveTransferEntries(transaction);

        assertThat(entryRepository.countByTransaction_Id(
                transaction.getId())).isEqualTo(2);
    }

    @Test
    void shouldCountEntriesByAccount() {

        Transaction transaction = createTransfer("TXN100000000001");

        saveTransferEntries(transaction);

        assertThat(entryRepository.countByAccount_Id(
                sourceAccount.getId())).isEqualTo(1);

        assertThat(entryRepository.countByAccount_Id(
                destinationAccount.getId())).isEqualTo(1);
    }

    @Test
    void shouldRetrieveOnlyRequestedAccountEntries() {

        Transaction transaction = createTransfer("TXN100000000001");

        saveTransferEntries(transaction);

        Page<TransactionEntry> result = entryRepository.findByAccount_Id(
                sourceAccount.getId(),
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);

        assertThat(result.getContent())
                .allMatch(entry -> entry.getAccount().getId()
                        .equals(sourceAccount.getId()));
    }

    @Test
    void shouldFilterEntriesByEntryType() {

        Transaction deposit = createDeposit(
                "TXN100000000001",
                sourceAccount);

        entryRepository.saveAndFlush(
                createEntry(
                        deposit,
                        sourceAccount,
                        EntryType.CREDIT,
                        "1000.00",
                        "1250.00"));

        Transaction withdrawal = createWithdrawal("TXN100000000002");

        entryRepository.saveAndFlush(
                createEntry(
                        withdrawal,
                        sourceAccount,
                        EntryType.DEBIT,
                        "1250.00",
                        "1000.00"));

        Page<TransactionEntry> result = entryRepository.findByAccount_IdAndEntryType(
                sourceAccount.getId(),
                EntryType.DEBIT,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);

        assertThat(result.getContent())
                .allMatch(entry -> entry.getEntryType() == EntryType.DEBIT);
    }

    @Test
    void shouldFilterEntriesByTransactionType() {

        Transaction transfer = createTransfer("TXN100000000001");

        saveTransferEntries(transfer);

        Transaction deposit = createDeposit(
                "TXN100000000002",
                sourceAccount);

        entryRepository.saveAndFlush(
                createEntry(
                        deposit,
                        sourceAccount,
                        EntryType.CREDIT,
                        "750.00",
                        "1000.00"));

        Page<TransactionEntry> result = entryRepository
                .findByAccount_IdAndTransaction_TransactionType(
                        sourceAccount.getId(),
                        TransactionType.TRANSFER,
                        PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);

        assertThat(result.getContent())
                .allMatch(entry -> entry.getTransaction().getTransactionType() == TransactionType.TRANSFER);
    }

    @Test
    void shouldSupportAccountHistoryPagination() {

        for (int i = 1; i <= 5; i++) {

            Transaction deposit = createDeposit(
                    "TXN" + (100000000000L + i),
                    sourceAccount);

            BigDecimal before = new BigDecimal("1000.00")
                    .add(new BigDecimal("250.00")
                            .multiply(BigDecimal.valueOf(i - 1)));

            BigDecimal after = before.add(new BigDecimal("250.00"));

            entryRepository.saveAndFlush(
                    createEntry(
                            deposit,
                            sourceAccount,
                            EntryType.CREDIT,
                            before.toPlainString(),
                            after.toPlainString()));
        }

        Page<TransactionEntry> result = entryRepository.findByAccount_Id(
                sourceAccount.getId(),
                PageRequest.of(0, 2));

        assertThat(result.getTotalElements()).isEqualTo(5);
        assertThat(result.getTotalPages()).isEqualTo(3);
        assertThat(result.getContent()).hasSize(2);
    }

    // ==========================================
    // Date Range and Statement Queries
    // ==========================================

    @Test
    void shouldRetrieveAccountHistoryWithinDateRange() {

        saveDatedDeposit(
                "TXN100000000001",
                START_DATE);

        saveDatedDeposit(
                "TXN100000000002",
                Instant.parse("2026-01-15T10:00:00Z"));

        saveDatedDeposit(
                "TXN100000000003",
                END_DATE);

        Page<TransactionEntry> result = entryRepository.findAccountHistory(
                sourceAccount.getId(),
                START_DATE,
                END_DATE,
                null,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(2);

        assertThat(result.getContent())
                .extracting(entry -> entry.getTransaction().getReferenceNumber())
                .containsExactlyInAnyOrder(
                        "TXN100000000001",
                        "TXN100000000002");
    }

    @Test
    void shouldFilterAccountHistoryByTransactionTypeAndDate() {

        Instant date = Instant.parse("2026-01-15T10:00:00Z");

        saveDatedDeposit(
                "TXN100000000001",
                date);

        Transaction withdrawal = createWithdrawal("TXN100000000002");

        TransactionEntry debit = createEntry(
                withdrawal,
                sourceAccount,
                EntryType.DEBIT,
                "1250.00",
                "1000.00");

        debit.setCreatedAt(date);

        entryRepository.saveAndFlush(debit);

        Page<TransactionEntry> result = entryRepository.findAccountHistory(
                sourceAccount.getId(),
                START_DATE,
                END_DATE,
                TransactionType.WITHDRAWAL,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);

        assertThat(result.getContent())
                .allMatch(entry -> entry.getEntryType() == EntryType.DEBIT);
    }

    @Test
    void shouldReturnStatementEntriesInChronologicalOrder() {

        saveDatedDeposit(
                "TXN100000000003",
                Instant.parse("2026-01-20T10:00:00Z"));

        saveDatedDeposit(
                "TXN100000000001",
                Instant.parse("2026-01-05T10:00:00Z"));

        saveDatedDeposit(
                "TXN100000000002",
                Instant.parse("2026-01-10T10:00:00Z"));

        List<TransactionEntry> result = entryRepository.findStatementEntries(
                sourceAccount.getId(),
                START_DATE,
                END_DATE);

        assertThat(result)
                .extracting(entry -> entry.getTransaction().getReferenceNumber())
                .containsExactly(
                        "TXN100000000001",
                        "TXN100000000002",
                        "TXN100000000003");
    }

    @Test
    void shouldReturnEmptyStatementWhenNoEntriesExist() {

        List<TransactionEntry> result = entryRepository.findStatementEntries(
                sourceAccount.getId(),
                START_DATE,
                END_DATE);

        assertThat(result).isEmpty();
    }

    // ==========================================
    // Database Constraints
    // ==========================================

    @Test
    void shouldRejectDuplicateTransactionAccountEntry() {

        Transaction transaction = createDeposit(
                "TXN100000000001",
                sourceAccount);

        entryRepository.saveAndFlush(
                createEntry(
                        transaction,
                        sourceAccount,
                        EntryType.CREDIT,
                        "1000.00",
                        "1250.00"));

        TransactionEntry duplicate = createEntry(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                "1000.00",
                "1250.00");

        assertThatThrownBy(() -> entryRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectIncorrectCreditBalanceCalculation() {

        Transaction transaction = createDeposit(
                "TXN100000000001",
                sourceAccount);

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                "1000.00",
                "1100.00");

        assertThatThrownBy(() -> entryRepository.saveAndFlush(entry))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectIncorrectDebitBalanceCalculation() {

        Transaction transaction = createWithdrawal("TXN100000000001");

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                "1000.00",
                "900.00");

        assertThatThrownBy(() -> entryRepository.saveAndFlush(entry))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectNegativeBalanceBefore() {

        Transaction transaction = createDeposit(
                "TXN100000000001",
                sourceAccount);

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                "-100.00",
                "150.00");

        assertThatThrownBy(() -> entryRepository.saveAndFlush(entry))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectNegativeBalanceAfter() {

        Transaction transaction = createWithdrawal("TXN100000000001");

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.DEBIT,
                "100.00",
                "-150.00");

        assertThatThrownBy(() -> entryRepository.saveAndFlush(entry))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectZeroEntryAmount() {

        Transaction transaction = createDeposit(
                "TXN100000000001",
                sourceAccount);

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                "1000.00",
                "1000.00");

        entry.setAmount(BigDecimal.ZERO);

        assertThatThrownBy(() -> entryRepository.saveAndFlush(entry))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectNegativeEntryAmount() {

        Transaction transaction = createDeposit(
                "TXN100000000001",
                sourceAccount);

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                "1000.00",
                "750.00");

        entry.setAmount(new BigDecimal("-250.00"));

        assertThatThrownBy(() -> entryRepository.saveAndFlush(entry))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ==========================================
    // Helper Methods
    // ==========================================

    private Account createAccount(
            Customer customer,
            String accountNumber,
            AccountType accountType) {

        Account account = new Account();

        account.setCustomer(customer);
        account.setAccountNumber(accountNumber);
        account.setAccountType(accountType);
        account.setBalance(new BigDecimal("1000.00"));

        return accountRepository.saveAndFlush(account);
    }

    private Transaction createBaseTransaction(
            String referenceNumber,
            TransactionType type) {

        Transaction transaction = new Transaction();

        transaction.setReferenceNumber(referenceNumber);
        transaction.setTransactionType(type);
        transaction.setAmount(new BigDecimal("250.00"));
        transaction.setIdempotencyKey(UUID.randomUUID());
        transaction.setRequestHash("a".repeat(64));

        return transaction;
    }

    private Transaction createDeposit(
            String referenceNumber,
            Account account) {

        Transaction transaction = createBaseTransaction(
                referenceNumber,
                TransactionType.DEPOSIT);

        transaction.setDestinationAccount(account);

        return transactionRepository.saveAndFlush(transaction);
    }

    private Transaction createWithdrawal(String referenceNumber) {

        Transaction transaction = createBaseTransaction(
                referenceNumber,
                TransactionType.WITHDRAWAL);

        transaction.setSourceAccount(sourceAccount);

        return transactionRepository.saveAndFlush(transaction);
    }

    private Transaction createTransfer(String referenceNumber) {

        Transaction transaction = createBaseTransaction(
                referenceNumber,
                TransactionType.TRANSFER);

        transaction.setSourceAccount(sourceAccount);
        transaction.setDestinationAccount(destinationAccount);

        return transactionRepository.saveAndFlush(transaction);
    }

    private TransactionEntry createEntry(
            Transaction transaction,
            Account account,
            EntryType entryType,
            String balanceBefore,
            String balanceAfter) {

        TransactionEntry entry = new TransactionEntry();

        entry.setTransaction(transaction);
        entry.setAccount(account);
        entry.setEntryType(entryType);
        entry.setAmount(new BigDecimal("250.00"));

        entry.setBalanceBefore(
                new BigDecimal(balanceBefore));

        entry.setBalanceAfter(
                new BigDecimal(balanceAfter));

        return entry;
    }

    private void saveTransferEntries(Transaction transaction) {

        entryRepository.saveAndFlush(
                createEntry(
                        transaction,
                        sourceAccount,
                        EntryType.DEBIT,
                        "1000.00",
                        "750.00"));

        entryRepository.saveAndFlush(
                createEntry(
                        transaction,
                        destinationAccount,
                        EntryType.CREDIT,
                        "1000.00",
                        "1250.00"));
    }

    private void saveDatedDeposit(
            String referenceNumber,
            Instant date) {

        Transaction transaction = createDeposit(
                referenceNumber,
                sourceAccount);

        TransactionEntry entry = createEntry(
                transaction,
                sourceAccount,
                EntryType.CREDIT,
                "1000.00",
                "1250.00");

        entry.setCreatedAt(date);

        entryRepository.saveAndFlush(entry);
    }
}