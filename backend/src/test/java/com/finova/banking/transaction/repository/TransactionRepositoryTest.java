package com.finova.banking.transaction.repository;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.account.repository.AccountRepository;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.repository.CustomerRepository;
import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.entity.TransactionStatus;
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
import com.finova.banking.security.entity.User;
import com.finova.banking.security.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TransactionRepositoryTest {

        @Container
        @ServiceConnection
        static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

        @Autowired
        private TransactionRepository transactionRepository;

        @Autowired
        private AccountRepository accountRepository;

        @Autowired
        private CustomerRepository customerRepository;
        @Autowired
        private UserRepository userRepository;

        @PersistenceContext
        private EntityManager entityManager;

        private Account sourceAccount;
        private Account destinationAccount;
        private User initiatingUser;
        private User secondUser;

        private static final String REQUEST_HASH = "a".repeat(64);

        @BeforeEach
        void setUp() {

                Customer customer = new Customer();

                customer.setFirstName("Alex");
                customer.setLastName("Morgan");
                customer.setEmail("alex@example.com");
                customer.setPhoneNumber("+15550101234");
                customer.setDateOfBirth(
                                LocalDate.of(1995, 5, 15));

                customer = customerRepository.saveAndFlush(customer);
                initiatingUser = createUser(
                                customer,
                                "alex@example.com");

                Customer secondCustomer = new Customer();

                secondCustomer.setFirstName("Emma");
                secondCustomer.setLastName("Wilson");
                secondCustomer.setEmail("emma@example.com");
                secondCustomer.setPhoneNumber("+15550105678");
                secondCustomer.setDateOfBirth(
                                LocalDate.of(1994, 8, 20));

                secondCustomer = customerRepository.saveAndFlush(
                                secondCustomer);

                secondUser = createUser(
                                secondCustomer,
                                "emma@example.com");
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
        // Transaction Persistence
        // ==========================================

        @Test
        void shouldSaveDepositTransaction() {

                Transaction transaction = createDeposit("TXN100000000001");

                Transaction saved = transactionRepository.saveAndFlush(transaction);

                entityManager.clear();

                Transaction retrieved = transactionRepository
                                .findById(saved.getId())
                                .orElseThrow();

                assertThat(retrieved.getId()).isNotNull();

                assertThat(retrieved.getReferenceNumber())
                                .isEqualTo("TXN100000000001");

                assertThat(retrieved.getTransactionType())
                                .isEqualTo(TransactionType.DEPOSIT);

                assertThat(retrieved.getSourceAccount())
                                .isNull();

                assertThat(retrieved.getDestinationAccount().getId())
                                .isEqualTo(destinationAccount.getId());

                assertThat(retrieved.getAmount())
                                .isEqualByComparingTo("250.00");

                assertThat(retrieved.getCurrency())
                                .isEqualTo("USD");

                assertThat(retrieved.getStatus())
                                .isEqualTo(TransactionStatus.COMPLETED);

                assertThat(retrieved.getCreatedAt())
                                .isNotNull();
        }

        @Test
        void shouldSaveWithdrawalTransaction() {

                Transaction transaction = createWithdrawal("TXN100000000001");

                Transaction saved = transactionRepository.saveAndFlush(transaction);

                entityManager.clear();

                Transaction retrieved = transactionRepository
                                .findById(saved.getId())
                                .orElseThrow();

                assertThat(retrieved.getTransactionType())
                                .isEqualTo(TransactionType.WITHDRAWAL);

                assertThat(retrieved.getSourceAccount().getId())
                                .isEqualTo(sourceAccount.getId());

                assertThat(retrieved.getDestinationAccount())
                                .isNull();
        }

        @Test
        void shouldSaveTransferTransaction() {

                Transaction transaction = createTransfer("TXN100000000001");

                Transaction saved = transactionRepository.saveAndFlush(transaction);

                entityManager.clear();

                Transaction retrieved = transactionRepository
                                .findById(saved.getId())
                                .orElseThrow();

                assertThat(retrieved.getTransactionType())
                                .isEqualTo(TransactionType.TRANSFER);

                assertThat(retrieved.getSourceAccount().getId())
                                .isEqualTo(sourceAccount.getId());

                assertThat(retrieved.getDestinationAccount().getId())
                                .isEqualTo(destinationAccount.getId());
        }

        // ==========================================
        // Reference Number Queries
        // ==========================================

        @Test
        void shouldFindTransactionByReferenceNumber() {

                Transaction saved = transactionRepository.saveAndFlush(
                                createDeposit("TXN100000000001"));

                assertThat(transactionRepository.findByReferenceNumber(
                                "TXN100000000001"))
                                .isPresent()
                                .get()
                                .extracting(Transaction::getId)
                                .isEqualTo(saved.getId());
        }

        @Test
        void shouldReturnEmptyForUnknownReferenceNumber() {

                assertThat(transactionRepository.findByReferenceNumber(
                                "TXN999999999999")).isEmpty();
        }

        @Test
        void shouldCheckReferenceNumberExistence() {

                transactionRepository.saveAndFlush(
                                createDeposit("TXN100000000001"));

                assertThat(transactionRepository.existsByReferenceNumber(
                                "TXN100000000001")).isTrue();

                assertThat(transactionRepository.existsByReferenceNumber(
                                "TXN999999999999")).isFalse();
        }

        // ==========================================
        // Idempotency Queries
        // ==========================================
        // ==========================================
        // Legacy Idempotency Queries
        // ==========================================

        @Test
        void shouldFindLegacyTransactionByIdempotencyKey() {

                Transaction saved = transactionRepository.saveAndFlush(
                                createDeposit("TXN100000000001"));

                entityManager.clear();

                assertThat(transactionRepository
                                .findByInitiatedByUserIsNullAndIdempotencyKey(
                                                saved.getIdempotencyKey()))
                                .isPresent()
                                .get()
                                .extracting(Transaction::getId)
                                .isEqualTo(saved.getId());
        }

        @Test
        void shouldReturnEmptyForUnknownLegacyIdempotencyKey() {

                assertThat(transactionRepository
                                .findByInitiatedByUserIsNullAndIdempotencyKey(
                                                UUID.randomUUID()))
                                .isEmpty();
        }

        @Test
        void shouldExcludeUserScopedTransactionFromLegacyLookup() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setInitiatedByUser(initiatingUser);

                Transaction saved = transactionRepository.saveAndFlush(transaction);

                entityManager.clear();

                assertThat(transactionRepository
                                .findByInitiatedByUserIsNullAndIdempotencyKey(
                                                saved.getIdempotencyKey()))
                                .isEmpty();
        }
        // ==========================================
        // User-Scoped Idempotency Queries
        // ==========================================

        @Test
        void shouldFindTransactionByUserIdAndIdempotencyKey() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setInitiatedByUser(initiatingUser);

                Transaction saved = transactionRepository.saveAndFlush(transaction);

                entityManager.clear();

                assertThat(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                initiatingUser.getId(),
                                                saved.getIdempotencyKey()))
                                .isPresent()
                                .get()
                                .extracting(Transaction::getId)
                                .isEqualTo(saved.getId());
        }

        @Test
        void shouldReturnEmptyForUnknownUserScopedKey() {

                assertThat(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                initiatingUser.getId(),
                                                UUID.randomUUID()))
                                .isEmpty();
        }

        @Test
        void shouldNotReturnAnotherUsersTransaction() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setInitiatedByUser(initiatingUser);

                Transaction saved = transactionRepository.saveAndFlush(transaction);

                entityManager.clear();

                assertThat(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                secondUser.getId(),
                                                saved.getIdempotencyKey()))
                                .isEmpty();
        }

        @Test
        void shouldCheckUserScopedIdempotencyKeyExistence() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setInitiatedByUser(initiatingUser);

                Transaction saved = transactionRepository.saveAndFlush(transaction);

                assertThat(transactionRepository
                                .existsByInitiatedByUser_IdAndIdempotencyKey(
                                                initiatingUser.getId(),
                                                saved.getIdempotencyKey()))
                                .isTrue();

                assertThat(transactionRepository
                                .existsByInitiatedByUser_IdAndIdempotencyKey(
                                                secondUser.getId(),
                                                saved.getIdempotencyKey()))
                                .isFalse();

                assertThat(transactionRepository
                                .existsByInitiatedByUser_IdAndIdempotencyKey(
                                                initiatingUser.getId(),
                                                UUID.randomUUID()))
                                .isFalse();
        }

        @Test
        void shouldExcludeLegacyTransactionFromUserScopedLookup() {

                Transaction saved = transactionRepository.saveAndFlush(
                                createDeposit("TXN100000000001"));

                assertThat(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                initiatingUser.getId(),
                                                saved.getIdempotencyKey()))
                                .isEmpty();
        }

        @Test
        void shouldCountTransactionsByInitiatingUser() {

                Transaction first = createDeposit("TXN100000000001");

                first.setInitiatedByUser(initiatingUser);

                Transaction second = createDeposit("TXN100000000002");

                second.setInitiatedByUser(initiatingUser);

                transactionRepository.saveAndFlush(first);
                transactionRepository.saveAndFlush(second);

                transactionRepository.saveAndFlush(
                                createDeposit("TXN100000000003"));

                assertThat(transactionRepository
                                .countByInitiatedByUser_Id(
                                                initiatingUser.getId()))
                                .isEqualTo(2L);

                assertThat(transactionRepository
                                .countByInitiatedByUser_Id(
                                                secondUser.getId()))
                                .isZero();
        }
        // ==========================================
        // Filtering and Pagination
        // ==========================================

        @Test
        void shouldFilterTransactionsByType() {

                transactionRepository.saveAndFlush(
                                createDeposit("TXN100000000001"));

                transactionRepository.saveAndFlush(
                                createWithdrawal("TXN100000000002"));

                transactionRepository.saveAndFlush(
                                createTransfer("TXN100000000003"));

                Page<Transaction> result = transactionRepository.findByTransactionType(
                                TransactionType.DEPOSIT,
                                PageRequest.of(0, 10));

                assertThat(result.getTotalElements())
                                .isEqualTo(1);

                assertThat(result.getContent())
                                .allMatch(transaction -> transaction.getTransactionType() == TransactionType.DEPOSIT);
        }

        @Test
        void shouldSupportTransactionPagination() {

                for (int i = 1; i <= 5; i++) {

                        transactionRepository.saveAndFlush(
                                        createDeposit(
                                                        "TXN" + (100000000000L + i)));
                }

                Page<Transaction> result = transactionRepository.findByTransactionType(
                                TransactionType.DEPOSIT,
                                PageRequest.of(0, 2));

                assertThat(result.getTotalElements()).isEqualTo(5);
                assertThat(result.getTotalPages()).isEqualTo(3);
                assertThat(result.getContent()).hasSize(2);
                assertThat(result.hasNext()).isTrue();
        }

        @Test
        void shouldFilterTransactionsByDateRange() {

                Instant startDate = Instant.parse("2026-01-01T00:00:00Z");

                Instant endDate = Instant.parse("2026-02-01T00:00:00Z");

                Transaction first = createDeposit("TXN100000000001");

                first.setCreatedAt(startDate);

                Transaction second = createDeposit("TXN100000000002");

                second.setCreatedAt(
                                Instant.parse("2026-01-15T10:00:00Z"));

                Transaction third = createDeposit("TXN100000000003");

                third.setCreatedAt(endDate);

                transactionRepository.saveAndFlush(first);
                transactionRepository.saveAndFlush(second);
                transactionRepository.saveAndFlush(third);

                Page<Transaction> result = transactionRepository
                                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                                                startDate,
                                                endDate,
                                                PageRequest.of(0, 10));

                assertThat(result.getTotalElements()).isEqualTo(2);

                assertThat(result.getContent())
                                .extracting(Transaction::getReferenceNumber)
                                .containsExactlyInAnyOrder(
                                                "TXN100000000001",
                                                "TXN100000000002");
        }

        // ==========================================
        // Database Constraint Validation
        // ==========================================

        @Test
        void shouldRejectDuplicateReferenceNumber() {

                transactionRepository.saveAndFlush(
                                createDeposit("TXN100000000001"));

                Transaction duplicate = createDeposit("TXN100000000001");

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(duplicate))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldAllowSameIdempotencyKeyForDifferentUsers() {

                UUID sharedKey = UUID.randomUUID();

                Transaction first = createDeposit("TXN100000000001");

                first.setInitiatedByUser(initiatingUser);
                first.setIdempotencyKey(sharedKey);

                Transaction second = createDeposit("TXN100000000002");

                second.setInitiatedByUser(secondUser);
                second.setIdempotencyKey(sharedKey);

                Transaction savedFirst = transactionRepository.saveAndFlush(first);

                Transaction savedSecond = transactionRepository.saveAndFlush(second);

                entityManager.clear();

                assertThat(savedFirst.getId())
                                .isNotEqualTo(savedSecond.getId());

                assertThat(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                initiatingUser.getId(),
                                                sharedKey))
                                .isPresent()
                                .get()
                                .extracting(Transaction::getId)
                                .isEqualTo(savedFirst.getId());

                assertThat(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                secondUser.getId(),
                                                sharedKey))
                                .isPresent()
                                .get()
                                .extracting(Transaction::getId)
                                .isEqualTo(savedSecond.getId());
        }

        @Test
        void shouldRejectDuplicateIdempotencyKeyForSameUser() {

                UUID sharedKey = UUID.randomUUID();

                Transaction first = createDeposit("TXN100000000001");

                first.setInitiatedByUser(initiatingUser);
                first.setIdempotencyKey(sharedKey);

                transactionRepository.saveAndFlush(first);

                Transaction duplicate = createDeposit("TXN100000000002");

                duplicate.setInitiatedByUser(initiatingUser);
                duplicate.setIdempotencyKey(sharedKey);

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(duplicate))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldAllowSameKeyForLegacyAndUserScopedTransactions() {

                UUID sharedKey = UUID.randomUUID();

                Transaction legacy = createDeposit("TXN100000000001");

                legacy.setIdempotencyKey(sharedKey);

                Transaction userScoped = createDeposit("TXN100000000002");

                userScoped.setInitiatedByUser(initiatingUser);
                userScoped.setIdempotencyKey(sharedKey);

                Transaction savedLegacy = transactionRepository.saveAndFlush(legacy);

                Transaction savedUserScoped = transactionRepository.saveAndFlush(userScoped);

                entityManager.clear();

                assertThat(transactionRepository
                                .findByInitiatedByUserIsNullAndIdempotencyKey(
                                                sharedKey))
                                .isPresent()
                                .get()
                                .extracting(Transaction::getId)
                                .isEqualTo(savedLegacy.getId());

                assertThat(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                initiatingUser.getId(),
                                                sharedKey))
                                .isPresent()
                                .get()
                                .extracting(Transaction::getId)
                                .isEqualTo(savedUserScoped.getId());
        }

        @Test
        void shouldAllowDifferentIdempotencyKeysForSameUser() {

                Transaction first = createDeposit("TXN100000000001");

                first.setInitiatedByUser(initiatingUser);

                Transaction second = createDeposit("TXN100000000002");

                second.setInitiatedByUser(initiatingUser);

                transactionRepository.saveAndFlush(first);
                transactionRepository.saveAndFlush(second);

                assertThat(first.getIdempotencyKey())
                                .isNotEqualTo(second.getIdempotencyKey());

                assertThat(transactionRepository
                                .countByInitiatedByUser_Id(
                                                initiatingUser.getId()))
                                .isEqualTo(2L);
        }

        @Test
        void shouldRejectDuplicateLegacyIdempotencyKey() {
                Transaction first = transactionRepository.saveAndFlush(
                        createDeposit("TXN100000000001"));

        Transaction duplicate = createDeposit("TXN100000000002");

        duplicate.setIdempotencyKey(first.getIdempotencyKey());

        assertThatThrownBy(() -> transactionRepository.saveAndFlush(duplicate))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

       @Test
        void shouldRejectZeroAmount() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setAmount(BigDecimal.ZERO);

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectNegativeAmount() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setAmount(new BigDecimal("-100.00"));

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectUnsupportedCurrency() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setCurrency("EUR");

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectInvalidReferenceNumber() {

                Transaction transaction = createDeposit("INVALID123");

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectInvalidRequestHash() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setRequestHash("invalid-hash");

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectDepositWithSourceAccount() {

                Transaction transaction = createDeposit("TXN100000000001");

                transaction.setSourceAccount(sourceAccount);

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectWithdrawalWithDestinationAccount() {

                Transaction transaction = createWithdrawal("TXN100000000001");

                transaction.setDestinationAccount(destinationAccount);

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectTransferToSameAccount() {

                Transaction transaction = createTransfer("TXN100000000001");

                transaction.setDestinationAccount(sourceAccount);

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void shouldRejectTransferWithoutDestinationAccount() {

                Transaction transaction = createTransfer("TXN100000000001");

                transaction.setDestinationAccount(null);

                assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        // ==========================================
        // Repository Locking Queries
        // ==========================================

        @Test
        void shouldRetrieveAccountWithPessimisticWriteLock() {

                entityManager.clear();

                Account account = accountRepository
                                .findByIdForUpdate(sourceAccount.getId())
                                .orElseThrow();

                assertThat(account.getId())
                                .isEqualTo(sourceAccount.getId());

                assertThat(entityManager.getLockMode(account))
                                .isEqualTo(
                                                jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }

        @Test
        void shouldRetrieveCustomerWithPessimisticReadLock() {

                UUID customerId = sourceAccount.getCustomer().getId();

                entityManager.clear();

                Customer customer = customerRepository
                                .findByIdForShare(customerId)
                                .orElseThrow();

                assertThat(customer.getId())
                                .isEqualTo(customerId);

                assertThat(entityManager.getLockMode(customer))
                                .isEqualTo(
                                                jakarta.persistence.LockModeType.PESSIMISTIC_READ);
        }

        @Test
        void shouldFindCustomerIdByAccountId() {

                assertThat(accountRepository.findCustomerIdByAccountId(
                                sourceAccount.getId())).contains(
                                                sourceAccount.getCustomer().getId());
        }

        // ==========================================
        // Helper Methods
        // ==========================================
        private User createUser(
                        Customer customer,
                        String email) {

                User user = new User();

                user.setCustomer(customer);
                user.setEmail(email);
                user.setPasswordHash("test-password-hash");
                user.setEnabled(true);
                user.setAccountNonLocked(true);

                return userRepository.saveAndFlush(user);
        }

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
                transaction.setCurrency("USD");
                transaction.setStatus(TransactionStatus.COMPLETED);
                transaction.setDescription("Repository test transaction");
                transaction.setIdempotencyKey(UUID.randomUUID());
                transaction.setRequestHash(REQUEST_HASH);

                return transaction;
        }

        private Transaction createDeposit(String referenceNumber) {

                Transaction transaction = createBaseTransaction(
                                referenceNumber,
                                TransactionType.DEPOSIT);

                transaction.setDestinationAccount(destinationAccount);

                return transaction;
        }

        private Transaction createWithdrawal(String referenceNumber) {

                Transaction transaction = createBaseTransaction(
                                referenceNumber,
                                TransactionType.WITHDRAWAL);

                transaction.setSourceAccount(sourceAccount);

                return transaction;
        }

        private Transaction createTransfer(String referenceNumber) {

                Transaction transaction = createBaseTransaction(
                                referenceNumber,
                                TransactionType.TRANSFER);

                transaction.setSourceAccount(sourceAccount);
                transaction.setDestinationAccount(destinationAccount);

                return transaction;
        }
}