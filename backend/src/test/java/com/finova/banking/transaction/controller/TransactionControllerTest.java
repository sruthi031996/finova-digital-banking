package com.finova.banking.transaction.controller;
import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.DuplicateResourceException;
import com.finova.banking.common.exception.ResourceNotFoundException;
import com.finova.banking.transaction.dto.*;
import com.finova.banking.transaction.entity.*;
import com.finova.banking.transaction.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.support.WithAnonymousUser;
import com.finova.banking.security.jwt.JwtService;
import com.finova.banking.security.service.CustomUserDetailsService;
import com.finova.banking.security.authorization.ResourceAuthorizationService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.finova.banking.security.config.SecurityConfig;
import org.springframework.context.annotation.Import;
@WebMvcTest(TransactionController.class)
@Import({SecurityConfig.class,
        com.finova.banking.security.config.CorsConfig.class,
        com.finova.banking.security.exception.CustomAuthenticationEntryPoint.class,
        com.finova.banking.security.exception.CustomAccessDeniedHandler.class})
@WithMockUser(username = "customer@example.com", roles = "CUSTOMER")
class TransactionControllerTest {
    @Autowired
    private org.springframework.web.context.WebApplicationContext webApplicationContext;
    private MockMvc mockMvc;
    @MockitoBean
    private TransactionService transactionService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;
    @MockitoBean
    private PasswordEncoder passwordEncoder;
    @MockitoBean(name = "resourceAuthorization")
    private ResourceAuthorizationService resourceAuthorizationService;

    @BeforeEach
    void setUpSecurity() {
        mockMvc = org.springframework.test.web.servlet.setup.MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
                .build();
        when(resourceAuthorizationService.canAccessAccount(
                any(Authentication.class), eq(SOURCE_ID))).thenReturn(true);
    }

    private static final String BASE_URL = "/api/v1/transactions";
    private static final UUID SOURCE_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID DESTINATION_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");
    private static final UUID TRANSACTION_ID = UUID.fromString(
            "33333333-3333-3333-3333-333333333333");
    private static final UUID IDEMPOTENCY_KEY = UUID.fromString(
            "44444444-4444-4444-4444-444444444444");
    private static final String REFERENCE = "TXN100000000001";
    private static final Instant CREATED_AT = Instant.parse("2026-12-04T12:00:00Z");
    // ==========================================
    // Successful Financial Operations
    // ==========================================
    @Test
    void shouldDepositMoneySuccessfully() throws Exception {
        when(transactionService.deposit(
                any(DepositRequest.class),
                eq(IDEMPOTENCY_KEY))).thenReturn(createDepositResponse());
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody("100.00")))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        BASE_URL + "/" + TRANSACTION_ID))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Deposit completed successfully"))
                .andExpect(jsonPath("$.data.id")
                        .value(TRANSACTION_ID.toString()))
                .andExpect(jsonPath("$.data.referenceNumber")
                        .value(REFERENCE))
                .andExpect(jsonPath("$.data.transactionType")
                        .value("DEPOSIT"))
                .andExpect(jsonPath("$.data.amount")
                        .value(100.00))
                .andExpect(jsonPath("$.data.currency")
                        .value("USD"))
                .andExpect(jsonPath("$.data.status")
                        .value("COMPLETED"))
                .andExpect(jsonPath("$.data.entries.length()")
                        .value(1))
                .andExpect(jsonPath("$.data.entries[0].entryType")
                        .value("CREDIT"))
                .andExpect(jsonPath("$.data.entries[0].balanceAfter")
                        .value(1100.00))
                .andExpect(jsonPath("$.data.requestHash")
                        .doesNotExist())
                .andExpect(jsonPath("$.data.idempotencyKey")
                        .doesNotExist());
        verify(transactionService).deposit(
                eq(new DepositRequest(
                        SOURCE_ID,
                        new BigDecimal("100.00"),
                        "Test transaction")),
                eq(IDEMPOTENCY_KEY));
    }
    @Test
    void shouldWithdrawMoneySuccessfully() throws Exception {
        when(transactionService.withdraw(
                any(WithdrawalRequest.class),
                eq(IDEMPOTENCY_KEY))).thenReturn(createWithdrawalResponse());
        mockMvc.perform(
                post(BASE_URL + "/withdraw")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody("100.00")))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        BASE_URL + "/" + TRANSACTION_ID))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Withdrawal completed successfully"))
                .andExpect(jsonPath("$.data.transactionType")
                        .value("WITHDRAWAL"))
                .andExpect(jsonPath("$.data.entries[0].entryType")
                        .value("DEBIT"))
                .andExpect(jsonPath("$.data.entries[0].balanceAfter")
                        .value(900.00));
    }
    @Test
    void shouldTransferMoneySuccessfully() throws Exception {
        when(transactionService.transfer(
                any(TransferRequest.class),
                eq(IDEMPOTENCY_KEY))).thenReturn(createTransferResponse());
        mockMvc.perform(
                post(BASE_URL + "/transfer")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferBody()))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        BASE_URL + "/" + TRANSACTION_ID))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Transfer completed successfully"))
                .andExpect(jsonPath("$.data.transactionType")
                        .value("TRANSFER"))
                .andExpect(jsonPath("$.data.sourceAccountId")
                        .value(SOURCE_ID.toString()))
                .andExpect(jsonPath("$.data.destinationAccountId")
                        .value(DESTINATION_ID.toString()))
                .andExpect(jsonPath("$.data.entries.length()")
                        .value(2))
                .andExpect(jsonPath("$.data.entries[0].entryType")
                        .value("DEBIT"))
                .andExpect(jsonPath("$.data.entries[1].entryType")
                        .value("CREDIT"))
                .andExpect(jsonPath("$.data.entries[0].balanceAfter")
                        .value(900.00))
                .andExpect(jsonPath("$.data.entries[1].balanceAfter")
                        .value(600.00));
    }
    // ==========================================
    // Idempotency Header Validation
    // ==========================================
    @ParameterizedTest
    @ValueSource(strings = {
            "deposit", "withdraw", "transfer"
    })
    void shouldRejectMissingIdempotencyHeader(
            String endpoint) throws Exception {
        mockMvc.perform(
                post(BASE_URL + "/" + endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(endpoint)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(transactionService);
    }
    @ParameterizedTest
    @ValueSource(strings = {
            "deposit", "withdraw", "transfer"
    })
    void shouldRejectInvalidIdempotencyHeader(
            String endpoint) throws Exception {
        mockMvc.perform(
                post(BASE_URL + "/" + endpoint)
                        .header("Idempotency-Key", "invalid-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(endpoint)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(transactionService);
    }
    // ==========================================
    // Request Body Validation
    // ==========================================
    @ParameterizedTest
    @ValueSource(strings = {
            "0",
            "-100.00",
            "0.001",
            "100.999",
            "100000000000000000.00"
    })
    void shouldRejectInvalidDepositAmounts(
            String amount) throws Exception {
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody(amount)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.amount").exists());
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectMissingAccountId() throws Exception {
        String body = """
                {
                    "amount": 100.00
                }
                """;
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.accountId").exists());
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectMissingWithdrawalAmount() throws Exception {
        String body = """
                {
                    "accountId": "%s"
                }
                """.formatted(SOURCE_ID);
        mockMvc.perform(
                post(BASE_URL + "/withdraw")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectMissingTransferDestination() throws Exception {
        String body = """
                {
                    "sourceAccountId": "%s",
                    "amount": 100.00
                }
                """.formatted(SOURCE_ID);
        mockMvc.perform(
                post(BASE_URL + "/transfer")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.destinationAccountId")
                        .exists());
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectDescriptionExceedingMaximumLength()
            throws Exception {
        String body = """
                {
                    "accountId": "%s",
                    "amount": 100.00,
                    "description": "%s"
                }
                """.formatted(SOURCE_ID, "a".repeat(256));
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.description")
                        .exists());
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));
        verifyNoInteractions(transactionService);
    }
    // ==========================================
    // Business Rules and Exception Handling
    // ==========================================
    @Test
    void shouldReturnBadRequestForInsufficientFunds()
            throws Exception {
        when(transactionService.withdraw(
                any(WithdrawalRequest.class),
                eq(IDEMPOTENCY_KEY))).thenThrow(
                        new BusinessRuleException("Insufficient funds"));
        mockMvc.perform(
                post(BASE_URL + "/withdraw")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody("100.00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message")
                        .value("Insufficient funds"));
    }
    @Test
    void shouldReturnBadRequestForFrozenAccount()
            throws Exception {
        when(transactionService.deposit(
                any(DepositRequest.class),
                eq(IDEMPOTENCY_KEY))).thenThrow(
                        new BusinessRuleException(
                                "Only active accounts can perform transactions"));
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody("100.00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
    }
    @Test
    void shouldReturnForbiddenForUnknownAccount()
            throws Exception {
        when(transactionService.deposit(
                any(DepositRequest.class),
                eq(IDEMPOTENCY_KEY))).thenThrow(
                        new AccessDeniedException("You do not have permission to access this account"));
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody("100.00")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode")
                        .value("ACCESS_DENIED"));
    }
    @Test
    void shouldReturnConflictForReusedIdempotencyKey()
            throws Exception {
        when(transactionService.deposit(
                any(DepositRequest.class),
                eq(IDEMPOTENCY_KEY))).thenThrow(
                        new DuplicateResourceException(
                                "Idempotency key has already been used with a different request"));
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody("200.00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("DUPLICATE_RESOURCE"));
    }
    @Test
    void shouldReturnInternalServerError() throws Exception {
        when(transactionService.deposit(
                any(DepositRequest.class),
                eq(IDEMPOTENCY_KEY))).thenThrow(
                        new IllegalStateException("Internal database error"));
        mockMvc.perform(
                post(BASE_URL + "/deposit")
                        .header(
                                "Idempotency-Key",
                                IDEMPOTENCY_KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(depositBody("100.00")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errorCode")
                        .value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message")
                        .value("An unexpected error occurred"));
    }
    // ==========================================
    // Transaction Retrieval
    // ==========================================
    @Test
    @WithMockUser(roles = "BANKER")
    void shouldRetrieveTransactionById() throws Exception {
        when(transactionService.getTransactionById(
                TRANSACTION_ID)).thenReturn(createDepositResponse());
        mockMvc.perform(
                get(BASE_URL + "/" + TRANSACTION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id")
                        .value(TRANSACTION_ID.toString()))
                .andExpect(jsonPath("$.data.referenceNumber")
                        .value(REFERENCE));
    }
    @Test
    @WithMockUser(roles = "BANKER")
    void shouldRejectUnknownTransactionId() throws Exception {
        when(transactionService.getTransactionById(
                TRANSACTION_ID)).thenThrow(
                        new ResourceNotFoundException(
                                "Transaction not found"));
        mockMvc.perform(
                get(BASE_URL + "/" + TRANSACTION_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }
    @Test
    @WithMockUser(roles = "BANKER")
    void shouldRejectMalformedTransactionId() throws Exception {
        mockMvc.perform(
                get(BASE_URL + "/invalid-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));
        verifyNoInteractions(transactionService);
    }
    @Test
    @WithMockUser(roles = "BANKER")
    void shouldRetrieveTransactionByReference()
            throws Exception {
        when(transactionService.getTransactionByReference(
                REFERENCE)).thenReturn(createDepositResponse());
        mockMvc.perform(
                get(BASE_URL + "/reference/" + REFERENCE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.referenceNumber")
                        .value(REFERENCE));
    }
    @Test
    @WithMockUser(roles = "BANKER")
    void shouldRejectUnknownReferenceNumber()
            throws Exception {
        when(transactionService.getTransactionByReference(
                REFERENCE)).thenThrow(
                        new ResourceNotFoundException(
                                "Transaction not found"));
        mockMvc.perform(
                get(BASE_URL + "/reference/" + REFERENCE))
                .andExpect(status().isNotFound());
    }
    // ==========================================
    // Transaction History
    // ==========================================
    @Test
    void shouldRetrieveAccountHistory() throws Exception {
        Pageable pageable = defaultPageable();
        when(transactionService.getAccountHistory(
                eq(SOURCE_ID),
                isNull(),
                isNull(),
                isNull(),
                eq(pageable))).thenReturn(
                        new PageImpl<>(
                                List.of(createHistoryResponse()),
                                pageable,
                                1));
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.first").value(true))
                .andExpect(jsonPath("$.data.last").value(true))
                .andExpect(jsonPath("$.data.content[0].transactionId")
                        .value(TRANSACTION_ID.toString()))
                .andExpect(jsonPath("$.data.content[0].entryType")
                        .value("CREDIT"));
    }
    @Test
    void shouldReturnEmptyAccountHistory() throws Exception {
        when(transactionService.getAccountHistory(
                eq(SOURCE_ID),
                isNull(),
                isNull(),
                isNull(),
                any(Pageable.class))).thenReturn(Page.empty(defaultPageable()));
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.empty").value(true));
    }
    @Test
    void shouldFilterHistoryByTransactionType()
            throws Exception {
        when(transactionService.getAccountHistory(
                eq(SOURCE_ID),
                isNull(),
                isNull(),
                eq(TransactionType.DEPOSIT),
                any(Pageable.class))).thenReturn(Page.empty(defaultPageable()));
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID)
                        .param("transactionType", "DEPOSIT"))
                .andExpect(status().isOk());
        verify(transactionService).getAccountHistory(
                eq(SOURCE_ID),
                isNull(),
                isNull(),
                eq(TransactionType.DEPOSIT),
                eq(defaultPageable()));
    }
    @Test
    void shouldFilterHistoryByDateRange() throws Exception {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant end = Instant.parse("2027-01-01T00:00:00Z");
        when(transactionService.getAccountHistory(
                eq(SOURCE_ID),
                eq(start),
                eq(end),
                isNull(),
                any(Pageable.class))).thenReturn(Page.empty(defaultPageable()));
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID)
                        .param("startDate", start.toString())
                        .param("endDate", end.toString()))
                .andExpect(status().isOk());
        verify(transactionService).getAccountHistory(
                eq(SOURCE_ID),
                eq(start),
                eq(end),
                isNull(),
                eq(defaultPageable()));
    }
    @Test
    void shouldRejectHistoryForUnknownAccount()
            throws Exception {
        when(transactionService.getAccountHistory(
                eq(SOURCE_ID),
                isNull(),
                isNull(),
                isNull(),
                any(Pageable.class))).thenThrow(
                        new ResourceNotFoundException("Account not found"));
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID))
                .andExpect(status().isNotFound());
    }
    // ==========================================
    // Pagination and Sorting Validation
    // ==========================================
    @Test
    void shouldSupportCustomPaginationAndSorting()
            throws Exception {
        Pageable pageable = PageRequest.of(
                1,
                5,
                Sort.by(Sort.Direction.ASC, "amount")
                        .and(Sort.by("id").ascending()));
        when(transactionService.getAccountHistory(
                eq(SOURCE_ID),
                isNull(),
                isNull(),
                isNull(),
                eq(pageable))).thenReturn(
                        new PageImpl<>(
                                List.of(createHistoryResponse()),
                                pageable,
                                6));
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID)
                        .param("page", "1")
                        .param("size", "5")
                        .param("sortBy", "amount")
                        .param("sortDirection", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(5))
                .andExpect(jsonPath("$.data.totalElements").value(6))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.last").value(true));
        verify(transactionService).getAccountHistory(
                eq(SOURCE_ID),
                isNull(),
                isNull(),
                isNull(),
                eq(pageable));
    }
    @ParameterizedTest
    @CsvSource({
            "page, -1",
            "size, 0",
            "size, 101",
            "sortBy, invalidField",
            "sortDirection, invalid"
    })
    void shouldRejectInvalidPaginationParameters(
            String parameter,
            String value) throws Exception {
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID)
                        .param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectInvalidTransactionTypeFilter()
            throws Exception {
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID)
                        .param("transactionType", "INVALID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectMalformedDateFilter() throws Exception {
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID)
                        .param("startDate", "invalid-date"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(transactionService);
    }
    @Test
    void shouldRejectInvalidDateRange() throws Exception {
        Instant start = Instant.parse("2027-01-01T00:00:00Z");
        Instant end = Instant.parse("2026-01-01T00:00:00Z");
        when(transactionService.getAccountHistory(
                eq(SOURCE_ID),
                eq(start),
                eq(end),
                isNull(),
                any(Pageable.class))).thenThrow(
                        new BusinessRuleException(
                                "Start date must be before end date"));
        mockMvc.perform(
                get(BASE_URL + "/account/" + SOURCE_ID)
                        .param("startDate", start.toString())
                        .param("endDate", end.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Start date must be before end date"));
    }
    // ==========================================
    // Security Tests
    // ==========================================
    @ParameterizedTest
    @ValueSource(strings = {"deposit", "withdraw", "transfer"})
    @WithAnonymousUser
    void shouldRejectAnonymousFinancialOperations(String endpoint) throws Exception {
        mockMvc.perform(post(BASE_URL + "/" + endpoint)
                .header("Idempotency-Key", IDEMPOTENCY_KEY.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(endpoint)))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(transactionService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"deposit", "withdraw", "transfer"})
    @WithMockUser(roles = "BANKER")
    void shouldRejectBankerFinancialOperations(String endpoint) throws Exception {
        mockMvc.perform(post(BASE_URL + "/" + endpoint)
                .header("Idempotency-Key", IDEMPOTENCY_KEY.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(endpoint)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(transactionService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"deposit", "withdraw", "transfer"})
    @WithMockUser(roles = "ADMIN")
    void shouldRejectAdminFinancialOperations(String endpoint) throws Exception {
        mockMvc.perform(post(BASE_URL + "/" + endpoint)
                .header("Idempotency-Key", IDEMPOTENCY_KEY.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(endpoint)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(transactionService);
    }

    @Test
    @WithAnonymousUser
    void shouldRejectAnonymousHistory() throws Exception {
        mockMvc.perform(get(BASE_URL + "/account/" + SOURCE_ID))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldRejectCustomerTransactionDetails() throws Exception {
        mockMvc.perform(get(BASE_URL + "/" + TRANSACTION_ID))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(BASE_URL + "/reference/" + REFERENCE))
                .andExpect(status().isForbidden());
        verifyNoInteractions(transactionService);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldAllowAdminTransactionDetails() throws Exception {
        when(transactionService.getTransactionById(TRANSACTION_ID))
                .thenReturn(createDepositResponse());
        mockMvc.perform(get(BASE_URL + "/" + TRANSACTION_ID))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectHistoryForUnownedAccount() throws Exception {
        when(resourceAuthorizationService.canAccessAccount(
                any(Authentication.class), eq(DESTINATION_ID))).thenReturn(false);
        mockMvc.perform(get(BASE_URL + "/account/" + DESTINATION_ID))
                .andExpect(status().isForbidden());
        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldReturnForbiddenWhenServiceDeniesOwnership() throws Exception {
        when(transactionService.deposit(any(DepositRequest.class), eq(IDEMPOTENCY_KEY)))
                .thenThrow(new AccessDeniedException("You do not have permission to access this account"));
        mockMvc.perform(post(BASE_URL + "/deposit")
                .header("Idempotency-Key", IDEMPOTENCY_KEY.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(depositBody("100.00")))
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // Test Helper Methods
    // ==========================================
    private String depositBody(String amount) {
        return """
                {
                    "accountId": "%s",
                    "amount": %s,
                    "description": "Test transaction"
                }
                """.formatted(SOURCE_ID, amount);
    }
    private String transferBody() {
        return """
                {
                    "sourceAccountId": "%s",
                    "destinationAccountId": "%s",
                    "amount": 100.00,
                    "description": "Test transaction"
                }
                """.formatted(SOURCE_ID, DESTINATION_ID);
    }
    private String requestBody(String endpoint) {
        return "transfer".equals(endpoint)
                ? transferBody()
                : depositBody("100.00");
    }
    private Pageable defaultPageable() {
        return PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by("id").ascending()));
    }
    private TransactionEntryResponse createEntry(
            UUID accountId,
            String accountNumber,
            EntryType entryType,
            String balanceBefore,
            String balanceAfter) {
        return new TransactionEntryResponse(
                UUID.randomUUID(),
                accountId,
                accountNumber,
                entryType,
                new BigDecimal("100.00"),
                new BigDecimal(balanceBefore),
                new BigDecimal(balanceAfter),
                CREATED_AT);
    }
    private TransactionResponse createDepositResponse() {
        return new TransactionResponse(
                TRANSACTION_ID,
                REFERENCE,
                TransactionType.DEPOSIT,
                null,
                SOURCE_ID,
                new BigDecimal("100.00"),
                "USD",
                TransactionStatus.COMPLETED,
                "Test transaction",
                List.of(createEntry(
                        SOURCE_ID,
                        "100000000001",
                        EntryType.CREDIT,
                        "1000.00",
                        "1100.00")),
                CREATED_AT);
    }
    private TransactionResponse createWithdrawalResponse() {
        return new TransactionResponse(
                TRANSACTION_ID,
                REFERENCE,
                TransactionType.WITHDRAWAL,
                SOURCE_ID,
                null,
                new BigDecimal("100.00"),
                "USD",
                TransactionStatus.COMPLETED,
                "Test transaction",
                List.of(createEntry(
                        SOURCE_ID,
                        "100000000001",
                        EntryType.DEBIT,
                        "1000.00",
                        "900.00")),
                CREATED_AT);
    }
    private TransactionResponse createTransferResponse() {
        return new TransactionResponse(
                TRANSACTION_ID,
                REFERENCE,
                TransactionType.TRANSFER,
                SOURCE_ID,
                DESTINATION_ID,
                new BigDecimal("100.00"),
                "USD",
                TransactionStatus.COMPLETED,
                "Test transaction",
                List.of(
                        createEntry(
                                SOURCE_ID,
                                "100000000001",
                                EntryType.DEBIT,
                                "1000.00",
                                "900.00"),
                        createEntry(
                                DESTINATION_ID,
                                "100000000002",
                                EntryType.CREDIT,
                                "500.00",
                                "600.00")),
                CREATED_AT);
    }
    private TransactionHistoryResponse createHistoryResponse() {
        return new TransactionHistoryResponse(
                UUID.randomUUID(),
                TRANSACTION_ID,
                REFERENCE,
                SOURCE_ID,
                TransactionType.DEPOSIT,
                EntryType.CREDIT,
                new BigDecimal("100.00"),
                "USD",
                new BigDecimal("1000.00"),
                new BigDecimal("1100.00"),
                TransactionStatus.COMPLETED,
                "Test transaction",
                CREATED_AT);
    }
}
