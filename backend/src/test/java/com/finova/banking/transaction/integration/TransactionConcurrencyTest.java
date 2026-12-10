package com.finova.banking.transaction.integration;

import com.finova.banking.account.dto.CreateAccountRequest;

import com.finova.banking.account.entity.AccountType;

import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.account.service.AccountService;

import com.finova.banking.customer.dto.CreateCustomerRequest;

import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.customer.service.CustomerService;

import com.finova.banking.common.exception.BusinessRuleException;

import com.finova.banking.common.exception.DuplicateResourceException;

import com.finova.banking.transaction.dto.DepositRequest;

import com.finova.banking.transaction.dto.WithdrawalRequest;

import com.finova.banking.transaction.dto.TransferRequest;

import com.finova.banking.transaction.dto.TransactionResponse;

import com.finova.banking.transaction.repository.TransactionRepository;

import com.finova.banking.transaction.repository.TransactionEntryRepository;

import com.finova.banking.transaction.service.TransactionService;

import com.finova.banking.security.entity.User;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.repository.UserRepository;
import com.finova.banking.security.repository.RoleRepository;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.jdbc.core.JdbcTemplate;

import org.testcontainers.junit.jupiter.Container;

import org.testcontainers.junit.jupiter.Testcontainers;

import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;

import java.time.LocalDate;

import java.util.ArrayList;

import java.util.List;

import java.util.UUID;

import java.util.concurrent.Callable;

import java.util.concurrent.CountDownLatch;

import java.util.concurrent.ExecutorService;

import java.util.concurrent.Executors;

import java.util.concurrent.Future;

import java.util.concurrent.TimeUnit;

import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest

@Testcontainers

class TransactionConcurrencyTest {

    @Container

    @ServiceConnection

    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired

    private TransactionService transactionService;

    @Autowired

    private CustomerService customerService;

    @Autowired

    private AccountService accountService;

    @Autowired

    private AccountRepository accountRepository;

    @Autowired

    private CustomerRepository customerRepository;

    @Autowired

    private TransactionRepository transactionRepository;

    @Autowired

    private TransactionEntryRepository entryRepository;

    @Autowired

    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    private UUID userId;
    private Authentication customerAuthentication;

    private void authenticateCustomer(UUID customerId) {
        User user = new User();
        user.setCustomer(customerRepository.findById(customerId).orElseThrow());
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setPasswordHash("test-password-hash");
        user.addRole(roleRepository.findByName(RoleName.CUSTOMER).orElseThrow());
        user = userRepository.saveAndFlush(user);
        userId = user.getId();
        FinovaUserPrincipal principal = new FinovaUserPrincipal(user);
        customerAuthentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(customerAuthentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    private UUID checkingId;

    private UUID savingsId;

    // ==========================================

    // Test Setup

    // ==========================================

    @BeforeEach

    void setUp() {

        removeFailureTrigger();

        entryRepository.deleteAll();

        transactionRepository.deleteAll();

        accountRepository.deleteAll();

        jdbcTemplate.update("DELETE FROM refresh_tokens");
        jdbcTemplate.update("DELETE FROM user_roles");
        jdbcTemplate.update("DELETE FROM users");
        customerRepository.deleteAll();

        UUID customerId = customerService.createCustomer(

                new CreateCustomerRequest(

                        "Emma",

                        "Wilson",

                        UUID.randomUUID() + "@example.com",

                        "+15550101234",

                        LocalDate.of(1995, 6, 15)))

                .id();

        authenticateCustomer(customerId);

        checkingId = accountService.createAccount(

                new CreateAccountRequest(

                        customerId,

                        AccountType.CHECKING))

                .id();

        savingsId = accountService.createAccount(

                new CreateAccountRequest(

                        customerId,

                        AccountType.SAVINGS))

                .id();

    }

    // ==========================================

    // Concurrent Deposit Tests

    // ==========================================

    @Test

    void shouldProcessConcurrentDepositsWithoutLostUpdates()

            throws Exception {

        int requestCount = 50;

        List<TransactionResponse> responses = executeConcurrently(

                requestCount,

                index -> () -> deposit(

                        checkingId,

                        "10.00",

                        UUID.randomUUID()));

        assertThat(responses).hasSize(50);

        assertThat(responses)

                .extracting(TransactionResponse::id)

                .doesNotHaveDuplicates();

        assertThat(responses)

                .extracting(TransactionResponse::referenceNumber)

                .doesNotHaveDuplicates();

        assertBalance(checkingId, "500.00");

        assertThat(transactionRepository.count())

                .isEqualTo(50);

        assertThat(entryRepository.count())

                .isEqualTo(50);

    }

    // ==========================================

    // Concurrent Withdrawal Tests

    // ==========================================

    @Test

    void shouldPreventConcurrentWithdrawalsFromOverdrawing()

            throws Exception {

        deposit(

                checkingId,

                "1000.00",

                UUID.randomUUID());

        List<Boolean> results = executeConcurrently(

                20,

                index -> () -> {

                    try {

                        transactionService.withdraw(

                                new WithdrawalRequest(

                                        checkingId,

                                        new BigDecimal("100.00"),

                                        "Concurrent withdrawal"),

                                UUID.randomUUID());

                        return true;

                    } catch (BusinessRuleException exception) {

                        assertThat(exception.getMessage())

                                .containsIgnoringCase(

                                        "Insufficient funds");

                        return false;

                    }

                });

        long successful = results.stream()

                .filter(Boolean::booleanValue)

                .count();

        long rejected = results.stream()

                .filter(result -> !result)

                .count();

        assertThat(successful).isEqualTo(10);

        assertThat(rejected).isEqualTo(10);

        assertBalance(checkingId, "0.00");

        // One initial deposit and ten withdrawals.

        assertThat(transactionRepository.count())

                .isEqualTo(11);

        assertThat(entryRepository.count())

                .isEqualTo(11);

    }

    // ==========================================

    // Concurrent Idempotency Tests

    // ==========================================

    @Test

    void shouldProcessConcurrentDuplicateRequestsOnlyOnce()

            throws Exception {

        UUID sharedKey = UUID.randomUUID();

        List<TransactionResponse> responses = executeConcurrently(

                20,

                index -> () -> deposit(

                        checkingId,

                        "100.00",

                        sharedKey));

        UUID originalTransactionId = responses.getFirst().id();

        String originalReference = responses.getFirst().referenceNumber();

        assertThat(responses)

                .allSatisfy(response -> {

                    assertThat(response.id())

                            .isEqualTo(originalTransactionId);

                    assertThat(response.referenceNumber())

                            .isEqualTo(originalReference);

                });

        assertBalance(checkingId, "100.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    @Test

    void shouldRejectConcurrentConflictingIdempotencyRequests()

            throws Exception {

        UUID sharedKey = UUID.randomUUID();

        List<Boolean> results = executeConcurrently(

                2,

                index -> () -> {

                    String amount = index == 0

                            ? "100.00"

                            : "200.00";

                    try {

                        deposit(

                                checkingId,

                                amount,

                                sharedKey);

                        return true;

                    } catch (DuplicateResourceException exception) {

                        return false;

                    }

                });

        assertThat(results)

                .containsExactlyInAnyOrder(true, false);

        BigDecimal persistedAmount = transactionRepository.findAll()

                .getFirst()

                .getAmount();

        assertThat(persistedAmount)

                .isIn(

                        new BigDecimal("100.00"),

                        new BigDecimal("200.00"));

        assertThat(getBalance(checkingId))

                .isEqualByComparingTo(persistedAmount);

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    // ==========================================

    // Concurrent Transfer Tests

    // ==========================================

    @Test

    void shouldProcessConcurrentTransfersWithoutLosingFunds()

            throws Exception {

        deposit(

                checkingId,

                "1000.00",

                UUID.randomUUID());

        List<TransactionResponse> responses = executeConcurrently(

                20,

                index -> () -> transfer(

                        checkingId,

                        savingsId,

                        "25.00",

                        UUID.randomUUID()));

        assertThat(responses).hasSize(20);

        assertThat(responses)

                .extracting(TransactionResponse::id)

                .doesNotHaveDuplicates();

        assertBalance(checkingId, "500.00");

        assertBalance(savingsId, "500.00");

        assertTotalBalance("1000.00");

        // One deposit and twenty transfers.

        assertThat(transactionRepository.count())

                .isEqualTo(21);

        // One deposit entry and forty transfer entries.

        assertThat(entryRepository.count())

                .isEqualTo(41);

    }

    @Test

    void shouldProcessOppositeDirectionTransfersWithoutDeadlocks()

            throws Exception {

        deposit(

                checkingId,

                "1000.00",

                UUID.randomUUID());

        deposit(

                savingsId,

                "1000.00",

                UUID.randomUUID());

        List<TransactionResponse> responses = executeConcurrently(

                40,

                index -> () -> {

                    boolean forward = index % 2 == 0;

                    UUID source = forward

                            ? checkingId

                            : savingsId;

                    UUID destination = forward

                            ? savingsId

                            : checkingId;

                    return transfer(

                            source,

                            destination,

                            "10.00",

                            UUID.randomUUID());

                });

        assertThat(responses).hasSize(40);

        assertBalance(checkingId, "1000.00");

        assertBalance(savingsId, "1000.00");

        assertTotalBalance("2000.00");

        assertThat(transactionRepository.count())

                .isEqualTo(42);

        assertThat(entryRepository.count())

                .isEqualTo(82);

    }

    // ==========================================

    // Atomic Rollback Tests

    // ==========================================

    @Test

    void shouldRollbackDepositWhenDatabaseCommitFails() {

        installFailureTrigger();

        try {

            assertThatThrownBy(

                    () -> deposit(

                            checkingId,

                            "500.00",

                            UUID.randomUUID()))

                    .isInstanceOf(RuntimeException.class)

                    .hasStackTraceContaining(

                            "FINOVA_FORCED_ROLLBACK");

            assertBalance(checkingId, "0.00");

            assertThat(transactionRepository.count())

                    .isZero();

            assertThat(entryRepository.count())

                    .isZero();

        } finally {

            removeFailureTrigger();

        }

    }

    @Test

    void shouldRollbackBothAccountsWhenTransferCommitFails() {

        deposit(

                checkingId,

                "1000.00",

                UUID.randomUUID());

        deposit(

                savingsId,

                "500.00",

                UUID.randomUUID());

        installFailureTrigger();

        try {

            assertThatThrownBy(

                    () -> transfer(

                            checkingId,

                            savingsId,

                            "300.00",

                            UUID.randomUUID()))

                    .isInstanceOf(RuntimeException.class)

                    .hasStackTraceContaining(

                            "FINOVA_FORCED_ROLLBACK");

            assertBalance(checkingId, "1000.00");

            assertBalance(savingsId, "500.00");

            assertTotalBalance("1500.00");

            // Only the two original deposits remain.

            assertThat(transactionRepository.count())

                    .isEqualTo(2);

            assertThat(entryRepository.count())

                    .isEqualTo(2);

        } finally {

            removeFailureTrigger();

        }

    }

    @Test

    void shouldAllowRetryAfterFailedTransaction() {

        UUID key = UUID.randomUUID();

        installFailureTrigger();

        try {

            assertThatThrownBy(

                    () -> deposit(

                            checkingId,

                            "250.00",

                            key))

                    .isInstanceOf(RuntimeException.class)

                    .hasStackTraceContaining(

                            "FINOVA_FORCED_ROLLBACK");

            assertBalance(checkingId, "0.00");

            assertThat(

                    transactionRepository

                            .findByInitiatedByUser_IdAndIdempotencyKey(userId, key))

                    .isEmpty();

        } finally {

            removeFailureTrigger();

        }

        TransactionResponse successfulResponse = deposit(

                checkingId,

                "250.00",

                key);

        TransactionResponse replayResponse = deposit(

                checkingId,

                "250.00",

                key);

        assertThat(replayResponse.id())

                .isEqualTo(successfulResponse.id());

        assertBalance(checkingId, "250.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    // ==========================================

    // Concurrent Execution Helper

    // ==========================================

    private <T> List<T> executeConcurrently(

            int requestCount,

            IntFunction<Callable<T>> taskFactory) throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(requestCount);

        CountDownLatch readyLatch = new CountDownLatch(requestCount);

        CountDownLatch startLatch = new CountDownLatch(1);

        List<Future<T>> futures = new ArrayList<>();

        try {

            for (int index = 0; index < requestCount; index++) {

                Callable<T> task = taskFactory.apply(index);

                futures.add(

                        executor.submit(() -> {

                            readyLatch.countDown();

                            if (!startLatch.await(

                                    30,

                                    TimeUnit.SECONDS)) {

                                throw new IllegalStateException(

                                        "Concurrent start timed out");

                            }

                            SecurityContextHolder.getContext().setAuthentication(customerAuthentication);
                            try {
                                return task.call();
                            } finally {
                                SecurityContextHolder.clearContext();
                            }

                        }));

            }

            assertThat(

                    readyLatch.await(

                            30,

                            TimeUnit.SECONDS))

                    .isTrue();

            // Release all worker threads.

            startLatch.countDown();

            List<T> results = new ArrayList<>();

            long deadline = System.nanoTime()

                    + TimeUnit.SECONDS.toNanos(60);

            for (Future<T> future : futures) {

                long remaining = deadline - System.nanoTime();

                if (remaining <= 0) {

                    throw new IllegalStateException(

                            "Concurrent execution timed out");

                }

                results.add(

                        future.get(

                                remaining,

                                TimeUnit.NANOSECONDS));

            }

            return results;

        } finally {

            startLatch.countDown();

            executor.shutdownNow();

            assertThat(

                    executor.awaitTermination(

                            30,

                            TimeUnit.SECONDS))

                    .isTrue();

        }

    }

    // ==========================================

    // Database Failure Simulation

    // ==========================================

    private void installFailureTrigger() {

        jdbcTemplate.execute("""

                CREATE OR REPLACE FUNCTION

                    finova_test_force_rollback()

                RETURNS trigger

                LANGUAGE plpgsql

                AS $$

                BEGIN

                    RAISE EXCEPTION

                        'FINOVA_FORCED_ROLLBACK';

                    RETURN NEW;

                END;

                $$

                """);

        jdbcTemplate.execute("""

                CREATE CONSTRAINT TRIGGER

                    finova_test_rollback_trigger

                AFTER INSERT ON transaction_entries

                DEFERRABLE INITIALLY DEFERRED

                FOR EACH ROW

                EXECUTE FUNCTION

                    finova_test_force_rollback()

                """);

    }

    private void removeFailureTrigger() {

        jdbcTemplate.execute("""

                DROP TRIGGER IF EXISTS

                    finova_test_rollback_trigger

                ON transaction_entries

                """);

        jdbcTemplate.execute("""

                DROP FUNCTION IF EXISTS

                    finova_test_force_rollback()

                """);

    }

    // ==========================================

    // Transaction Helpers

    // ==========================================

    private TransactionResponse deposit(

            UUID accountId,

            String amount,

            UUID key) {

        return transactionService.deposit(

                new DepositRequest(

                        accountId,

                        new BigDecimal(amount),

                        "Concurrency test deposit"),

                key);

    }

    private TransactionResponse transfer(

            UUID sourceId,

            UUID destinationId,

            String amount,

            UUID key) {

        return transactionService.transfer(

                new TransferRequest(

                        sourceId,

                        destinationId,

                        new BigDecimal(amount),

                        "Concurrency test transfer"),

                key);

    }

    // ==========================================

    // Database Assertion Helpers

    // ==========================================

    private BigDecimal getBalance(UUID accountId) {

        return accountRepository.findById(accountId)

                .orElseThrow()

                .getBalance();

    }

    private void assertBalance(

            UUID accountId,

            String expected) {

        assertThat(getBalance(accountId))

                .isEqualByComparingTo(

                        new BigDecimal(expected));

    }

    private void assertTotalBalance(String expected) {

        BigDecimal total = getBalance(checkingId)

                .add(getBalance(savingsId));

        assertThat(total)

                .isEqualByComparingTo(

                        new BigDecimal(expected));

    }

}
