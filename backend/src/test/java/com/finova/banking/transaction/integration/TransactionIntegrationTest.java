package com.finova.banking.transaction.integration;

import com.finova.banking.account.entity.Account;

import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.transaction.entity.EntryType;

import com.finova.banking.transaction.entity.Transaction;

import com.finova.banking.transaction.entity.TransactionEntry;

import com.finova.banking.transaction.entity.TransactionType;

import com.finova.banking.transaction.repository.TransactionRepository;

import com.finova.banking.transaction.repository.TransactionEntryRepository;

import com.jayway.jsonpath.JsonPath;

import com.finova.banking.security.entity.User;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.repository.UserRepository;
import com.finova.banking.security.repository.RoleRepository;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.junit.jupiter.api.AfterEach;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import org.springframework.http.MediaType;

import org.springframework.test.web.servlet.MockMvc;

import org.springframework.test.web.servlet.ResultActions;

import org.testcontainers.junit.jupiter.Container;

import org.testcontainers.junit.jupiter.Testcontainers;

import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;

import java.util.List;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest

@AutoConfigureMockMvc

@Testcontainers

class TransactionIntegrationTest {

    @Container

    @ServiceConnection

    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired

    private MockMvc mockMvc;

    @Autowired

    private TransactionRepository transactionRepository;

    @Autowired

    private TransactionEntryRepository entryRepository;

    @Autowired

    private AccountRepository accountRepository;

    @Autowired

    private CustomerRepository customerRepository;

    private static final String BASE_URL = "/api/v1/transactions";

    private UUID customerId;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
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

    void setUp() throws Exception {

        // Delete child records before parent records.

        entryRepository.deleteAll();

        transactionRepository.deleteAll();

        accountRepository.deleteAll();

        jdbcTemplate.update("DELETE FROM refresh_tokens");
        jdbcTemplate.update("DELETE FROM user_roles");
        jdbcTemplate.update("DELETE FROM users");
        customerRepository.deleteAll();

        customerId = createCustomer();
        authenticateCustomer(customerId);

        checkingId = createAccount(

                customerId,

                "CHECKING");

        savingsId = createAccount(

                customerId,

                "SAVINGS");

    }

    // ==========================================

    // Deposit Integration Tests

    // ==========================================

    @Test

    void shouldDepositMoneyAndPersistTransaction()

            throws Exception {

        UUID transactionId = deposit(

                checkingId,

                "1000.00");

        assertBalance(checkingId, "1000.00");

        Transaction transaction = findTransaction(transactionId);

        assertThat(transaction.getTransactionType())

                .isEqualTo(TransactionType.DEPOSIT);

        assertThat(transaction.getAmount())

                .isEqualByComparingTo("1000.00");

        assertThat(transaction.getReferenceNumber())

                .matches("TXN[0-9]{12}");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        List<TransactionEntry> entries = findEntries(transactionId);

        assertThat(entries).hasSize(1);

        TransactionEntry entry = entries.getFirst();

        assertThat(entry.getEntryType())

                .isEqualTo(EntryType.CREDIT);

        assertThat(entry.getBalanceBefore())

                .isEqualByComparingTo("0.00");

        assertThat(entry.getBalanceAfter())

                .isEqualByComparingTo("1000.00");

    }

    @Test

    void shouldAccumulateMultipleDeposits()

            throws Exception {

        deposit(checkingId, "100.00");

        deposit(checkingId, "250.00");

        deposit(checkingId, "50.00");

        assertBalance(checkingId, "400.00");

        assertThat(transactionRepository.count())

                .isEqualTo(3);

        assertThat(entryRepository.count())

                .isEqualTo(3);

    }

    @Test

    void shouldRejectDepositIntoUnknownAccount()

            throws Exception {

        performDeposit(

                UUID.randomUUID(),

                "100.00",

                UUID.randomUUID())

                .andExpect(status().isForbidden())

                .andExpect(jsonPath("$.errorCode")

                        .value("ACCESS_DENIED"));

        assertNoTransactions();

        assertBalance(checkingId, "0.00");

    }

    // ==========================================

    // Withdrawal Integration Tests

    // ==========================================

    @Test

    void shouldWithdrawMoneyAndPersistDebitEntry()

            throws Exception {

        deposit(checkingId, "1000.00");

        UUID transactionId = withdraw(

                checkingId,

                "200.00");

        assertBalance(checkingId, "800.00");

        Transaction transaction = findTransaction(transactionId);

        assertThat(transaction.getTransactionType())

                .isEqualTo(TransactionType.WITHDRAWAL);

        TransactionEntry entry = findEntries(transactionId).getFirst();

        assertThat(entry.getEntryType())

                .isEqualTo(EntryType.DEBIT);

        assertThat(entry.getBalanceBefore())

                .isEqualByComparingTo("1000.00");

        assertThat(entry.getBalanceAfter())

                .isEqualByComparingTo("800.00");

        assertThat(transactionRepository.count())

                .isEqualTo(2);

    }

    @Test

    void shouldRejectWithdrawalWithInsufficientFunds()

            throws Exception {

        deposit(checkingId, "100.00");

        performWithdrawal(

                checkingId,

                "150.00",

                UUID.randomUUID())

                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.message")

                        .value("Insufficient funds"));

        assertBalance(checkingId, "100.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    @Test

    void shouldAllowWithdrawalOfEntireBalance()

            throws Exception {

        deposit(checkingId, "500.00");

        withdraw(checkingId, "500.00");

        assertBalance(checkingId, "0.00");

        assertThat(transactionRepository.count())

                .isEqualTo(2);

        assertThat(entryRepository.count())

                .isEqualTo(2);

    }

    // ==========================================

    // Fund Transfer Integration Tests

    // ==========================================

    @Test

    void shouldTransferFundsAndPersistBothEntries()

            throws Exception {

        deposit(checkingId, "1000.00");

        deposit(savingsId, "500.00");

        UUID transactionId = transfer(

                checkingId,

                savingsId,

                "300.00");

        assertBalance(checkingId, "700.00");

        assertBalance(savingsId, "800.00");

        Transaction transaction = findTransaction(transactionId);

        assertThat(transaction.getTransactionType())

                .isEqualTo(TransactionType.TRANSFER);

        List<TransactionEntry> entries = findEntries(transactionId);

        assertThat(entries).hasSize(2);

        TransactionEntry debit = entries.stream()

                .filter(entry -> entry.getEntryType() == EntryType.DEBIT)

                .findFirst()

                .orElseThrow();

        TransactionEntry credit = entries.stream()

                .filter(entry -> entry.getEntryType() == EntryType.CREDIT)

                .findFirst()

                .orElseThrow();

        assertThat(debit.getAmount())

                .isEqualByComparingTo("300.00");

        assertThat(debit.getBalanceBefore())

                .isEqualByComparingTo("1000.00");

        assertThat(debit.getBalanceAfter())

                .isEqualByComparingTo("700.00");

        assertThat(credit.getBalanceBefore())

                .isEqualByComparingTo("500.00");

        assertThat(credit.getBalanceAfter())

                .isEqualByComparingTo("800.00");

        assertThat(

                findAccount(checkingId).getBalance()

                        .add(findAccount(savingsId).getBalance()))

                .isEqualByComparingTo("1500.00");

        assertThat(transactionRepository.count())

                .isEqualTo(3);

        assertThat(entryRepository.count())

                .isEqualTo(4);

    }

    @Test

    void shouldRejectTransferWithInsufficientFunds()

            throws Exception {

        deposit(checkingId, "100.00");

        performTransfer(

                checkingId,

                savingsId,

                "200.00",

                UUID.randomUUID())

                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.message")

                        .value("Insufficient funds"));

        assertBalance(checkingId, "100.00");

        assertBalance(savingsId, "0.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    @Test

    void shouldRejectTransferToSameAccount()

            throws Exception {

        deposit(checkingId, "500.00");

        performTransfer(

                checkingId,

                checkingId,

                "100.00",

                UUID.randomUUID())

                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.message")

                        .value(

                                "Source and destination accounts must be different"));

        assertBalance(checkingId, "500.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

    }

    @Test

    void shouldRejectTransferToUnknownDestination()

            throws Exception {

        deposit(checkingId, "500.00");

        performTransfer(

                checkingId,

                UUID.randomUUID(),

                "100.00",

                UUID.randomUUID())

                .andExpect(status().isForbidden());

        assertBalance(checkingId, "500.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    // ==========================================

    // Idempotency Integration Tests

    // ==========================================

    @Test

    void shouldPreventDuplicateDeposit()

            throws Exception {

        UUID key = UUID.randomUUID();

        UUID firstId = extractId(

                performDeposit(

                        checkingId,

                        "1000.00",

                        key).andExpect(status().isCreated()));

        UUID secondId = extractId(

                performDeposit(

                        checkingId,

                        "1000.00",

                        key).andExpect(status().isCreated()));

        assertThat(secondId).isEqualTo(firstId);

        assertBalance(checkingId, "1000.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    @Test

    void shouldPreventDuplicateWithdrawal()

            throws Exception {

        deposit(checkingId, "1000.00");

        UUID key = UUID.randomUUID();

        UUID firstId = extractId(

                performWithdrawal(

                        checkingId,

                        "200.00",

                        key).andExpect(status().isCreated()));

        UUID secondId = extractId(

                performWithdrawal(

                        checkingId,

                        "200.00",

                        key).andExpect(status().isCreated()));

        assertThat(secondId).isEqualTo(firstId);

        assertBalance(checkingId, "800.00");

        assertThat(transactionRepository.count())

                .isEqualTo(2);

        assertThat(entryRepository.count())

                .isEqualTo(2);

    }

    @Test

    void shouldPreventDuplicateTransfer()

            throws Exception {

        deposit(checkingId, "1000.00");

        UUID key = UUID.randomUUID();

        UUID firstId = extractId(

                performTransfer(

                        checkingId,

                        savingsId,

                        "300.00",

                        key).andExpect(status().isCreated()));

        UUID secondId = extractId(

                performTransfer(

                        checkingId,

                        savingsId,

                        "300.00",

                        key).andExpect(status().isCreated()));

        assertThat(secondId).isEqualTo(firstId);

        assertBalance(checkingId, "700.00");

        assertBalance(savingsId, "300.00");

        assertThat(transactionRepository.count())

                .isEqualTo(2);

        assertThat(entryRepository.count())

                .isEqualTo(3);

    }

    @Test

    void shouldRejectConflictingIdempotencyKey()

            throws Exception {

        UUID key = UUID.randomUUID();

        performDeposit(

                checkingId,

                "100.00",

                key).andExpect(status().isCreated());

        performDeposit(

                checkingId,

                "200.00",

                key)

                .andExpect(status().isConflict())

                .andExpect(jsonPath("$.errorCode")

                        .value("DUPLICATE_RESOURCE"));

        assertBalance(checkingId, "100.00");

        assertThat(transactionRepository.count())

                .isEqualTo(1);

        assertThat(entryRepository.count())

                .isEqualTo(1);

    }

    // ==========================================

    // Customer and Account Eligibility Tests

    // ==========================================

    @Test

    void shouldRejectDepositIntoFrozenAccount()

            throws Exception {

        updateAccountStatus(checkingId, "FROZEN");

        performDeposit(

                checkingId,

                "100.00",

                UUID.randomUUID())

                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.message")

                        .value(

                                "Only active accounts can perform transactions"));

        assertBalance(checkingId, "0.00");

        assertNoTransactions();

    }

    @Test

    void shouldRejectDepositIntoClosedAccount()

            throws Exception {

        updateAccountStatus(checkingId, "CLOSED");

        performDeposit(

                checkingId,

                "100.00",

                UUID.randomUUID()).andExpect(status().isBadRequest());

        assertBalance(checkingId, "0.00");

        assertNoTransactions();

    }

    @Test

    void shouldRejectTransactionForSuspendedCustomer()

            throws Exception {

        long version = customerRepository

                .findById(customerId)

                .orElseThrow()

                .getVersion();

        mockMvc.perform(

                patch("/api/v1/customers/"

                        + customerId + "/status").with(user("banker").roles("BANKER"))

                        .contentType(MediaType.APPLICATION_JSON)

                        .content("""

                                {

                                    "status": "SUSPENDED",

                                    "version": %d

                                }

                                """.formatted(version)))

                .andExpect(status().isOk());

        performDeposit(

                checkingId,

                "100.00",

                UUID.randomUUID())

                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.message")

                        .value(

                                "Only active customers can perform transactions"));

        assertBalance(checkingId, "0.00");

        assertNoTransactions();

    }

    // ==========================================

    // Transaction Retrieval Tests

    // ==========================================

    @Test

    void shouldRetrievePersistedTransactionById()

            throws Exception {

        UUID transactionId = deposit(

                checkingId,

                "100.00");

        mockMvc.perform(

                get(BASE_URL + "/" + transactionId).with(user("banker").roles("BANKER")))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.id")

                        .value(transactionId.toString()))

                .andExpect(jsonPath("$.data.amount")

                        .value(100.00))

                .andExpect(jsonPath("$.data.entries.length()")

                        .value(1));

    }

    @Test

    void shouldRetrievePersistedTransactionByReference()

            throws Exception {

        UUID transactionId = deposit(

                checkingId,

                "100.00");

        String reference = findTransaction(transactionId)

                .getReferenceNumber();

        mockMvc.perform(

                get(BASE_URL + "/reference/" + reference).with(user("banker").roles("BANKER")))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.id")

                        .value(transactionId.toString()))

                .andExpect(jsonPath("$.data.referenceNumber")

                        .value(reference));

    }

    // ==========================================

    // Transaction History Tests

    // ==========================================

    @Test

    void shouldRetrieveCompleteAccountHistory()

            throws Exception {

        deposit(checkingId, "1000.00");

        withdraw(checkingId, "200.00");

        transfer(checkingId, savingsId, "300.00");

        mockMvc.perform(

                get(BASE_URL + "/account/" + checkingId).with(authentication(customerAuthentication)))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.totalElements")

                        .value(3))

                .andExpect(jsonPath("$.data.content.length()")

                        .value(3));

        mockMvc.perform(

                get(BASE_URL + "/account/" + savingsId).with(authentication(customerAuthentication)))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.totalElements")

                        .value(1))

                .andExpect(jsonPath("$.data.content[0].entryType")

                        .value("CREDIT"));

        assertBalance(checkingId, "500.00");

        assertBalance(savingsId, "300.00");

    }

    @Test

    void shouldFilterHistoryByTransactionType()

            throws Exception {

        deposit(checkingId, "1000.00");

        withdraw(checkingId, "100.00");

        deposit(checkingId, "200.00");

        mockMvc.perform(

                get(BASE_URL + "/account/" + checkingId).with(authentication(customerAuthentication))

                        .param("transactionType", "DEPOSIT"))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.totalElements")

                        .value(2))

                .andExpect(jsonPath(

                        "$.data.content[0].transactionType").value("DEPOSIT"))

                .andExpect(jsonPath(

                        "$.data.content[1].transactionType").value("DEPOSIT"));

    }

    @Test

    void shouldPaginateAndSortTransactionHistory()

            throws Exception {

        deposit(checkingId, "300.00");

        deposit(checkingId, "100.00");

        deposit(checkingId, "200.00");

        mockMvc.perform(

                get(BASE_URL + "/account/" + checkingId).with(authentication(customerAuthentication))

                        .param("page", "0")

                        .param("size", "2")

                        .param("sortBy", "amount")

                        .param("sortDirection", "asc"))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.totalElements")

                        .value(3))

                .andExpect(jsonPath("$.data.totalPages")

                        .value(2))

                .andExpect(jsonPath("$.data.content[0].amount")

                        .value(100.00))

                .andExpect(jsonPath("$.data.content[1].amount")

                        .value(200.00));

        mockMvc.perform(

                get(BASE_URL + "/account/" + checkingId).with(authentication(customerAuthentication))

                        .param("page", "1")

                        .param("size", "2")

                        .param("sortBy", "amount")

                        .param("sortDirection", "asc"))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.content.length()")

                        .value(1))

                .andExpect(jsonPath("$.data.content[0].amount")

                        .value(300.00))

                .andExpect(jsonPath("$.data.last")

                        .value(true));

    }

    @Test

    void shouldFilterHistoryByDateRange()

            throws Exception {

        UUID transactionId = deposit(

                checkingId,

                "100.00");

        var createdAt = findTransaction(transactionId)

                .getCreatedAt();

        mockMvc.perform(

                get(BASE_URL + "/account/" + checkingId).with(authentication(customerAuthentication))

                        .param(

                                "startDate",

                                createdAt.minusSeconds(60).toString())

                        .param(

                                "endDate",

                                createdAt.plusSeconds(60).toString()))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.totalElements")

                        .value(1));

        mockMvc.perform(

                get(BASE_URL + "/account/" + checkingId).with(authentication(customerAuthentication))

                        .param(

                                "startDate",

                                createdAt.plusSeconds(60).toString())

                        .param(

                                "endDate",

                                createdAt.plusSeconds(120).toString()))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.totalElements")

                        .value(0));

    }

    // ==========================================

    // Request Validation Tests

    // ==========================================

    @Test

    void shouldRejectInvalidAmountWithoutPersistingData()

            throws Exception {

        performDeposit(

                checkingId,

                "-100.00",

                UUID.randomUUID())

                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.errorCode")

                        .value("VALIDATION_FAILED"));

        assertBalance(checkingId, "0.00");

        assertNoTransactions();

    }

    @Test

    void shouldRejectMissingIdempotencyKey()

            throws Exception {

        mockMvc.perform(

                post(BASE_URL + "/deposit").with(authentication(customerAuthentication))

                        .contentType(MediaType.APPLICATION_JSON)

                        .content(transactionBody(

                                checkingId,

                                "100.00")))

                .andExpect(status().isBadRequest());

        assertBalance(checkingId, "0.00");

        assertNoTransactions();

    }

    // ==========================================

    // Customer and Account Helpers

    // ==========================================

    private UUID createCustomer() throws Exception {

        String email = UUID.randomUUID() + "@example.com";

        String body = """

                {

                    "firstName": "Emma",

                    "lastName": "Wilson",

                    "email": "%s",

                    "phoneNumber": "+15550101234",

                    "dateOfBirth": "1995-06-15"

                }

                """.formatted(email);

        return extractId(

                mockMvc.perform(

                        post("/api/v1/customers").with(user("banker").roles("BANKER"))

                                .contentType(MediaType.APPLICATION_JSON)

                                .content(body))

                        .andExpect(status().isCreated()));

    }

    private UUID createAccount(

            UUID customerId,

            String accountType) throws Exception {

        String body = """

                {

                    "customerId": "%s",

                    "accountType": "%s"

                }

                """.formatted(customerId, accountType);

        return extractId(

                mockMvc.perform(

                        post("/api/v1/accounts").with(user("banker").roles("BANKER"))

                                .contentType(MediaType.APPLICATION_JSON)

                                .content(body))

                        .andExpect(status().isCreated()));

    }

    private void updateAccountStatus(

            UUID accountId,

            String status) throws Exception {

        long version = findAccount(accountId)

                .getVersion();

        String body = """

                {

                    "status": "%s",

                    "version": %d

                }

                """.formatted(status, version);

        mockMvc.perform(

                patch("/api/v1/accounts/"

                        + accountId + "/status").with(user("banker").roles("BANKER"))

                        .contentType(MediaType.APPLICATION_JSON)

                        .content(body))

                .andExpect(status().isOk());

    }

    // ==========================================

    // Transaction Request Helpers

    // ==========================================

    private ResultActions performDeposit(

            UUID accountId,

            String amount,

            UUID key) throws Exception {

        return mockMvc.perform(

                post(BASE_URL + "/deposit").with(authentication(customerAuthentication))

                        .header(

                                "Idempotency-Key",

                                key.toString())

                        .contentType(MediaType.APPLICATION_JSON)

                        .content(transactionBody(

                                accountId,

                                amount)));

    }

    private ResultActions performWithdrawal(

            UUID accountId,

            String amount,

            UUID key) throws Exception {

        return mockMvc.perform(

                post(BASE_URL + "/withdraw").with(authentication(customerAuthentication))

                        .header(

                                "Idempotency-Key",

                                key.toString())

                        .contentType(MediaType.APPLICATION_JSON)

                        .content(transactionBody(

                                accountId,

                                amount)));

    }

    private ResultActions performTransfer(

            UUID sourceId,

            UUID destinationId,

            String amount,

            UUID key) throws Exception {

        String body = """

                {

                    "sourceAccountId": "%s",

                    "destinationAccountId": "%s",

                    "amount": %s,

                    "description": "Integration test transfer"

                }

                """.formatted(

                sourceId,

                destinationId,

                amount);

        return mockMvc.perform(

                post(BASE_URL + "/transfer").with(authentication(customerAuthentication))

                        .header(

                                "Idempotency-Key",

                                key.toString())

                        .contentType(MediaType.APPLICATION_JSON)

                        .content(body));

    }

    private String transactionBody(

            UUID accountId,

            String amount) {

        return """

                {

                    "accountId": "%s",

                    "amount": %s,

                    "description": "Integration test transaction"

                }

                """.formatted(accountId, amount);

    }

    private UUID deposit(

            UUID accountId,

            String amount) throws Exception {

        return extractId(

                performDeposit(

                        accountId,

                        amount,

                        UUID.randomUUID()).andExpect(status().isCreated()));

    }

    private UUID withdraw(

            UUID accountId,

            String amount) throws Exception {

        return extractId(

                performWithdrawal(

                        accountId,

                        amount,

                        UUID.randomUUID()).andExpect(status().isCreated()));

    }

    private UUID transfer(

            UUID sourceId,

            UUID destinationId,

            String amount) throws Exception {

        return extractId(

                performTransfer(

                        sourceId,

                        destinationId,

                        amount,

                        UUID.randomUUID()).andExpect(status().isCreated()));

    }

    // ==========================================

    // Database Assertion Helpers

    // ==========================================

    private UUID extractId(

            ResultActions result) throws Exception {

        String response = result

                .andReturn()

                .getResponse()

                .getContentAsString();

        String id = JsonPath.read(

                response,

                "$.data.id");

        return UUID.fromString(id);

    }

    private Account findAccount(UUID accountId) {

        return accountRepository.findById(accountId)

                .orElseThrow();

    }

    private Transaction findTransaction(

            UUID transactionId) {

        return transactionRepository.findById(transactionId)

                .orElseThrow();

    }

    private List<TransactionEntry> findEntries(

            UUID transactionId) {

        return entryRepository

                .findByTransaction_IdOrderByEntryTypeDesc(

                        transactionId);

    }

    private void assertBalance(

            UUID accountId,

            String expectedBalance) {

        assertThat(findAccount(accountId).getBalance())

                .isEqualByComparingTo(

                        new BigDecimal(expectedBalance));

    }

    private void assertNoTransactions() {

        assertThat(transactionRepository.count())

                .isZero();

        assertThat(entryRepository.count())

                .isZero();

    }

}
