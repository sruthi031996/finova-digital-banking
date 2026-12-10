package com.finova.banking.transaction.integration;

import com.finova.banking.account.dto.CreateAccountRequest;

import com.finova.banking.account.entity.AccountType;

import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.account.service.AccountService;

import com.finova.banking.customer.dto.CreateCustomerRequest;

import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.customer.service.CustomerService;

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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.Test;

import org.junit.jupiter.params.ParameterizedTest;

import org.junit.jupiter.params.provider.CsvSource;

import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.test.web.servlet.MockMvc;

import org.springframework.test.web.servlet.ResultActions;

import org.testcontainers.junit.jupiter.Container;

import org.testcontainers.junit.jupiter.Testcontainers;

import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;

import java.time.Instant;

import java.time.LocalDate;

import java.time.OffsetDateTime;

import java.time.ZoneOffset;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest

@AutoConfigureMockMvc

@Testcontainers

class AccountStatementIntegrationTest {

    @Container

    @ServiceConnection

    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired

    private MockMvc mockMvc;

    @Autowired

    private CustomerService customerService;

    @Autowired

    private AccountService accountService;

    @Autowired

    private TransactionService transactionService;

    @Autowired

    private CustomerRepository customerRepository;

    @Autowired

    private AccountRepository accountRepository;

    @Autowired

    private TransactionRepository transactionRepository;

    @Autowired

    private TransactionEntryRepository entryRepository;

    @Autowired

    private JdbcTemplate jdbcTemplate;

    private static final String START = "2026-12-01T00:00:00Z";

    private static final String END = "2027-01-01T00:00:00Z";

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

    @BeforeEach

    void setUp() {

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

    // Empty Account Statement

    // ==========================================

    @Test

    void shouldGenerateEmptyAccountStatement()

            throws Exception {

        statement(checkingId, START, END)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.success").value(true))

                .andExpect(jsonPath("$.data.accountId")

                        .value(checkingId.toString()))

                .andExpect(jsonPath("$.data.currency")

                        .value("USD"))

                .andExpect(jsonPath("$.data.openingBalance")

                        .value(0.00))

                .andExpect(jsonPath("$.data.closingBalance")

                        .value(0.00))

                .andExpect(jsonPath("$.data.totalCredits")

                        .value(0.00))

                .andExpect(jsonPath("$.data.totalDebits")

                        .value(0.00))

                .andExpect(jsonPath("$.data.transactionCount")

                        .value(0))

                .andExpect(jsonPath("$.data.entries")

                        .isEmpty());

    }

    // ==========================================

    // Financial Reconciliation

    // ==========================================

    @Test

    void shouldCalculateCreditsDebitsAndClosingBalance()

            throws Exception {

        deposit(

                checkingId,

                "1000.00",

                "2026-12-02T10:00:00Z");

        deposit(

                checkingId,

                "500.00",

                "2026-12-03T10:00:00Z");

        withdraw(

                checkingId,

                "200.00",

                "2026-12-04T10:00:00Z");

        statement(checkingId, START, END)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.openingBalance")

                        .value(0.00))

                .andExpect(jsonPath("$.data.totalCredits")

                        .value(1500.00))

                .andExpect(jsonPath("$.data.totalDebits")

                        .value(200.00))

                .andExpect(jsonPath("$.data.closingBalance")

                        .value(1300.00))

                .andExpect(jsonPath("$.data.transactionCount")

                        .value(3))

                .andExpect(jsonPath("$.data.entries[0].amount")

                        .value(1000.00))

                .andExpect(jsonPath("$.data.entries[1].amount")

                        .value(500.00))

                .andExpect(jsonPath("$.data.entries[2].amount")

                        .value(200.00));

    }

    @Test

    void shouldCalculateHistoricalOpeningBalance()

            throws Exception {

        deposit(

                checkingId,

                "1000.00",

                "2026-11-15T10:00:00Z");

        withdraw(

                checkingId,

                "200.00",

                "2026-11-20T10:00:00Z");

        deposit(

                checkingId,

                "500.00",

                "2026-12-05T10:00:00Z");

        withdraw(

                checkingId,

                "100.00",

                "2026-12-10T10:00:00Z");

        // Outside the requested statement period.

        deposit(

                checkingId,

                "900.00",

                "2027-01-05T10:00:00Z");

        statement(checkingId, START, END)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.openingBalance")

                        .value(800.00))

                .andExpect(jsonPath("$.data.totalCredits")

                        .value(500.00))

                .andExpect(jsonPath("$.data.totalDebits")

                        .value(100.00))

                .andExpect(jsonPath("$.data.closingBalance")

                        .value(1200.00))

                .andExpect(jsonPath("$.data.transactionCount")

                        .value(2));

    }

    @Test

    void shouldPreserveOpeningBalanceForEmptyPeriod()

            throws Exception {

        deposit(

                checkingId,

                "750.00",

                "2026-11-15T10:00:00Z");

        statement(checkingId, START, END)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.openingBalance")

                        .value(750.00))

                .andExpect(jsonPath("$.data.closingBalance")

                        .value(750.00))

                .andExpect(jsonPath("$.data.totalCredits")

                        .value(0.00))

                .andExpect(jsonPath("$.data.totalDebits")

                        .value(0.00))

                .andExpect(jsonPath("$.data.transactionCount")

                        .value(0));

    }

    // ==========================================

    // Date Boundary Validation

    // ==========================================

    @Test

    void shouldIncludeStartDateAndExcludeEndDate()

            throws Exception {

        deposit(

                checkingId,

                "100.00",

                "2026-11-30T23:59:59Z");

        deposit(

                checkingId,

                "200.00",

                START);

        deposit(

                checkingId,

                "300.00",

                "2026-12-31T23:59:59Z");

        deposit(

                checkingId,

                "400.00",

                END);

        statement(checkingId, START, END)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.openingBalance")

                        .value(100.00))

                .andExpect(jsonPath("$.data.totalCredits")

                        .value(500.00))

                .andExpect(jsonPath("$.data.closingBalance")

                        .value(600.00))

                .andExpect(jsonPath("$.data.transactionCount")

                        .value(2));

    }

    // ==========================================

    // Transfer Statements

    // ==========================================

    @Test

    void shouldReflectTransferInBothAccountStatements()

            throws Exception {

        deposit(

                checkingId,

                "1000.00",

                "2026-11-15T10:00:00Z");

        TransactionResponse transfer = transactionService.transfer(

                new TransferRequest(

                        checkingId,

                        savingsId,

                        new BigDecimal("300.00"),

                        "Statement test transfer"),

                UUID.randomUUID());

        setTransactionDate(

                transfer.id(),

                "2026-12-10T10:00:00Z");

        statement(checkingId, START, END)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.openingBalance")

                        .value(1000.00))

                .andExpect(jsonPath("$.data.totalDebits")

                        .value(300.00))

                .andExpect(jsonPath("$.data.closingBalance")

                        .value(700.00))

                .andExpect(jsonPath("$.data.entries[0].entryType")

                        .value("DEBIT"));

        statement(savingsId, START, END)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.openingBalance")

                        .value(0.00))

                .andExpect(jsonPath("$.data.totalCredits")

                        .value(300.00))

                .andExpect(jsonPath("$.data.closingBalance")

                        .value(300.00))

                .andExpect(jsonPath("$.data.entries[0].entryType")

                        .value("CREDIT"));

    }

    // ==========================================

    // Negative API Tests

    // ==========================================

    @Test

    void shouldRejectUnknownAccount()

            throws Exception {

        statement(UUID.randomUUID(), START, END)

                .andExpect(status().isForbidden())

                .andExpect(jsonPath("$.errorCode")

                        .value("ACCESS_DENIED"));

    }

    @ParameterizedTest

    @CsvSource({

            "2027-01-01T00:00:00Z,2026-12-01T00:00:00Z",

            "2026-12-01T00:00:00Z,2026-12-01T00:00:00Z",

            "2025-01-01T00:00:00Z,2027-01-01T00:00:00Z"

    })

    void shouldRejectInvalidDateRange(

            String startDate,

            String endDate) throws Exception {

        statement(checkingId, startDate, endDate)

                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.errorCode")

                        .value("BUSINESS_RULE_VIOLATION"));

    }

    @ParameterizedTest

    @ValueSource(strings = {

            "startDate",

            "endDate"

    })

    void shouldRejectMissingDateParameter(

            String suppliedParameter) throws Exception {

        String value = suppliedParameter.equals("startDate")

                ? START

                : END;

        mockMvc.perform(

                get(statementUrl(checkingId)).with(authentication(customerAuthentication))

                        .param(suppliedParameter, value))

                .andExpect(status().isBadRequest());

    }

    @Test

    void shouldRejectMalformedDate()

            throws Exception {

        statement(

                checkingId,

                "invalid-date",

                END).andExpect(status().isBadRequest());

    }

    // ==========================================

    // Test Helpers

    // ==========================================

    private String statementUrl(UUID accountId) {

        return "/api/v1/transactions/account/"

                + accountId

                + "/statement";

    }

    private ResultActions statement(

            UUID accountId,

            String startDate,

            String endDate) throws Exception {

        return mockMvc.perform(

                get(statementUrl(accountId)).with(authentication(customerAuthentication))

                        .param("startDate", startDate)

                        .param("endDate", endDate));

    }

    private void deposit(

            UUID accountId,

            String amount,

            String date) {

        TransactionResponse response = transactionService.deposit(

                new DepositRequest(

                        accountId,

                        new BigDecimal(amount),

                        "Statement test deposit"),

                UUID.randomUUID());

        setTransactionDate(response.id(), date);

    }

    private void withdraw(

            UUID accountId,

            String amount,

            String date) {

        TransactionResponse response = transactionService.withdraw(

                new WithdrawalRequest(

                        accountId,

                        new BigDecimal(amount),

                        "Statement test withdrawal"),

                UUID.randomUUID());

        setTransactionDate(response.id(), date);

    }

    private void setTransactionDate(

            UUID transactionId,

            String date) {

        OffsetDateTime timestamp = Instant.parse(date)

                .atOffset(ZoneOffset.UTC);

        jdbcTemplate.update(

                """

                        UPDATE transactions

                        SET created_at = ?

                        WHERE id = ?

                        """,

                timestamp,

                transactionId);

        jdbcTemplate.update(

                """

                        UPDATE transaction_entries

                        SET created_at = ?

                        WHERE transaction_id = ?

                        """,

                timestamp,

                transactionId);

    }

}
