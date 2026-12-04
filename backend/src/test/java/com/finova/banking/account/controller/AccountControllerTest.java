package com.finova.banking.account.controller;

import com.finova.banking.account.dto.AccountBalanceResponse;
import com.finova.banking.account.dto.AccountResponse;
import com.finova.banking.account.dto.CreateAccountRequest;
import com.finova.banking.account.dto.UpdateAccountStatusRequest;

import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.account.service.AccountService;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.ResourceNotFoundException;
import com.finova.banking.common.exception.VersionConflictException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    private static final String BASE_URL = "/api/v1/accounts";

    private static final UUID CUSTOMER_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID ACCOUNT_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    private static final String ACCOUNT_NUMBER = "100000000001";

    private static final Instant TIMESTAMP = Instant.parse("2026-12-01T10:00:00Z");

    // ==============================
    // Test Data Helpers
    // ==============================

    private AccountResponse createAccountResponse(
            AccountStatus status,
            Long version) {

        return new AccountResponse(
                ACCOUNT_ID,
                CUSTOMER_ID,
                ACCOUNT_NUMBER,
                AccountType.CHECKING,
                new BigDecimal("0.00"),
                "USD",
                status,
                TIMESTAMP,
                TIMESTAMP,
                version);
    }

    private Page<AccountResponse> createAccountPage() {

        return new PageImpl<>(
                List.of(
                        createAccountResponse(
                                AccountStatus.ACTIVE,
                                0L)),
                PageRequest.of(0, 10),
                1);
    }

    private String validCreateRequest() {

        return """
                {
                    "customerId": "%s",
                    "accountType": "CHECKING"
                }
                """.formatted(CUSTOMER_ID);
    }

    private String statusRequest(
            String status,
            long version) {

        return """
                {
                    "status": "%s",
                    "version": %d
                }
                """.formatted(status, version);
    }

    // ==============================
    // Create Account Tests
    // ==============================

    @Test
    @DisplayName("Should create account and return HTTP 201")
    void shouldCreateAccount() throws Exception {

        when(accountService.createAccount(
                any(CreateAccountRequest.class))).thenReturn(
                        createAccountResponse(
                                AccountStatus.ACTIVE,
                                0L));

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateRequest()))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        BASE_URL + "/" + ACCOUNT_ID))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Account created successfully"))
                .andExpect(jsonPath("$.data.id")
                        .value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.data.customerId")
                        .value(CUSTOMER_ID.toString()))
                .andExpect(jsonPath("$.data.accountNumber")
                        .value(ACCOUNT_NUMBER))
                .andExpect(jsonPath("$.data.accountType")
                        .value("CHECKING"))
                .andExpect(jsonPath("$.data.balance").value(0.0))
                .andExpect(jsonPath("$.data.currency").value("USD"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.timestamp").exists());

        verify(accountService).createAccount(
                new CreateAccountRequest(
                        CUSTOMER_ID,
                        AccountType.CHECKING));
    }

    @Test
    @DisplayName("Should reject missing customer ID")
    void shouldRejectMissingCustomerId() throws Exception {

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "accountType": "CHECKING"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.customerId").exists());

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject missing account type")
    void shouldRejectMissingAccountType() throws Exception {

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "customerId": "%s"
                                }
                                """.formatted(CUSTOMER_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.accountType").exists());

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject invalid account type")
    void shouldRejectInvalidAccountType() throws Exception {

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "customerId": "%s",
                                    "accountType": "CREDIT"
                                }
                                """.formatted(CUSTOMER_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject invalid customer UUID")
    void shouldRejectInvalidCustomerUuid() throws Exception {

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "customerId": "invalid-id",
                                    "accountType": "CHECKING"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should return 404 for unknown customer")
    void shouldRejectUnknownCustomer() throws Exception {

        when(accountService.createAccount(
                any(CreateAccountRequest.class))).thenThrow(
                        new ResourceNotFoundException(
                                "Customer not found"));

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateRequest()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message")
                        .value("Customer not found"));
    }

    @Test
    @DisplayName("Should reject inactive customer")
    void shouldRejectInactiveCustomer() throws Exception {

        when(accountService.createAccount(
                any(CreateAccountRequest.class))).thenThrow(
                        new BusinessRuleException(
                                "Only active customers can open accounts"));

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateRequest()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    @DisplayName("Should reject malformed JSON")
    void shouldRejectMalformedJson() throws Exception {

        mockMvc.perform(
                post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));

        verifyNoInteractions(accountService);
    }

    // ==============================
    // Retrieve Account by ID Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve account by ID")
    void shouldRetrieveAccountById() throws Exception {

        when(accountService.getAccountById(ACCOUNT_ID))
                .thenReturn(
                        createAccountResponse(
                                AccountStatus.ACTIVE,
                                0L));

        mockMvc.perform(
                get(BASE_URL + "/{id}", ACCOUNT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id")
                        .value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.data.accountNumber")
                        .value(ACCOUNT_NUMBER));

        verify(accountService).getAccountById(ACCOUNT_ID);
    }

    @Test
    @DisplayName("Should return 404 for unknown account ID")
    void shouldRejectUnknownAccountId() throws Exception {

        when(accountService.getAccountById(ACCOUNT_ID))
                .thenThrow(
                        new ResourceNotFoundException(
                                "Account not found"));

        mockMvc.perform(
                get(BASE_URL + "/{id}", ACCOUNT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("Should reject invalid account UUID")
    void shouldRejectInvalidAccountUuid() throws Exception {

        mockMvc.perform(
                get(BASE_URL + "/invalid-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));

        verifyNoInteractions(accountService);
    }

    // ==============================
    // Retrieve by Account Number
    // ==============================

    @Test
    @DisplayName("Should retrieve account by account number")
    void shouldRetrieveAccountByNumber() throws Exception {

        when(accountService.getAccountByNumber(
                ACCOUNT_NUMBER)).thenReturn(
                        createAccountResponse(
                                AccountStatus.ACTIVE,
                                0L));

        mockMvc.perform(
                get(
                        BASE_URL + "/number/{accountNumber}",
                        ACCOUNT_NUMBER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountNumber")
                        .value(ACCOUNT_NUMBER));

        verify(accountService)
                .getAccountByNumber(ACCOUNT_NUMBER);
    }

    @Test
    @DisplayName("Should reject invalid account number")
    void shouldRejectInvalidAccountNumber() throws Exception {

        when(accountService.getAccountByNumber("123"))
                .thenThrow(
                        new BusinessRuleException(
                                "Account number must contain exactly 12 digits"));

        mockMvc.perform(
                get(BASE_URL + "/number/123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    @DisplayName("Should return 404 for unknown account number")
    void shouldRejectUnknownAccountNumber() throws Exception {

        when(accountService.getAccountByNumber(
                ACCOUNT_NUMBER)).thenThrow(
                        new ResourceNotFoundException(
                                "Account not found"));

        mockMvc.perform(
                get(
                        BASE_URL + "/number/{accountNumber}",
                        ACCOUNT_NUMBER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    // ==============================
    // Retrieve All Accounts
    // ==============================

    @Test
    @DisplayName("Should retrieve accounts with default pagination")
    void shouldRetrieveAllAccounts() throws Exception {

        when(accountService.getAllAccounts(
                any(Pageable.class))).thenReturn(createAccountPage());

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.first").value(true))
                .andExpect(jsonPath("$.data.last").value(true))
                .andExpect(jsonPath("$.data.empty").value(false));

        Pageable expectedPageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by("id").ascending()));

        verify(accountService)
                .getAllAccounts(expectedPageable);
    }

    @Test
    @DisplayName("Should support custom pagination and sorting")
    void shouldSupportCustomPagination() throws Exception {

        Pageable expectedPageable = PageRequest.of(
                1,
                5,
                Sort.by(Sort.Direction.ASC, "balance")
                        .and(Sort.by("id").ascending()));

        when(accountService.getAllAccounts(
                expectedPageable)).thenReturn(Page.empty(expectedPageable));

        mockMvc.perform(
                get(BASE_URL)
                        .param("page", "1")
                        .param("size", "5")
                        .param("sortBy", "balance")
                        .param("sortDirection", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(5));

        verify(accountService)
                .getAllAccounts(expectedPageable);
    }

    @Test
    @DisplayName("Should return empty account list")
    void shouldReturnEmptyAccountList() throws Exception {

        when(accountService.getAllAccounts(
                any(Pageable.class))).thenReturn(
                        Page.empty(PageRequest.of(0, 10)));

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)))
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.empty").value(true));
    }

    @ParameterizedTest
    @CsvSource({
            "page,-1",
            "size,0",
            "size,-1",
            "size,101",
            "sortBy,password",
            "sortDirection,invalid"
    })
    @DisplayName("Should reject invalid pagination parameters")
    void shouldRejectInvalidPagination(
            String parameter,
            String value) throws Exception {

        mockMvc.perform(
                get(BASE_URL)
                        .param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject nonnumeric page parameter")
    void shouldRejectNonnumericPage() throws Exception {

        mockMvc.perform(
                get(BASE_URL)
                        .param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));

        verifyNoInteractions(accountService);
    }

    // ==============================
    // Retrieve Customer Accounts
    // ==============================

    @Test
    @DisplayName("Should retrieve customer accounts")
    void shouldRetrieveCustomerAccounts() throws Exception {

        when(accountService.getAccountsByCustomer(
                eq(CUSTOMER_ID),
                any(Pageable.class))).thenReturn(createAccountPage());

        mockMvc.perform(
                get(
                        BASE_URL + "/customer/{customerId}",
                        CUSTOMER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].customerId")
                        .value(CUSTOMER_ID.toString()));

        verify(accountService).getAccountsByCustomer(
                eq(CUSTOMER_ID),
                any(Pageable.class));
    }

    @Test
    @DisplayName("Should return 404 for unknown customer accounts")
    void shouldRejectUnknownCustomerAccounts() throws Exception {

        when(accountService.getAccountsByCustomer(
                eq(CUSTOMER_ID),
                any(Pageable.class))).thenThrow(
                        new ResourceNotFoundException(
                                "Customer not found"));

        mockMvc.perform(
                get(
                        BASE_URL + "/customer/{customerId}",
                        CUSTOMER_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("Should reject invalid customer path UUID")
    void shouldRejectInvalidCustomerPathUuid() throws Exception {

        mockMvc.perform(
                get(BASE_URL + "/customer/invalid-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));

        verifyNoInteractions(accountService);
    }

    // ==============================
    // Account Filtering Tests
    // ==============================

    @Test
    @DisplayName("Should filter accounts by status")
    void shouldFilterByStatus() throws Exception {

        when(accountService.filterAccounts(
                eq(AccountStatus.ACTIVE),
                isNull(),
                any(Pageable.class))).thenReturn(createAccountPage());

        mockMvc.perform(
                get(BASE_URL + "/filter")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].status")
                        .value("ACTIVE"));

        verify(accountService).filterAccounts(
                eq(AccountStatus.ACTIVE),
                isNull(),
                any(Pageable.class));
    }

    @Test
    @DisplayName("Should filter accounts by type")
    void shouldFilterByType() throws Exception {

        when(accountService.filterAccounts(
                isNull(),
                eq(AccountType.CHECKING),
                any(Pageable.class))).thenReturn(createAccountPage());

        mockMvc.perform(
                get(BASE_URL + "/filter")
                        .param("accountType", "CHECKING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].accountType")
                        .value("CHECKING"));

        verify(accountService).filterAccounts(
                isNull(),
                eq(AccountType.CHECKING),
                any(Pageable.class));
    }

    @Test
    @DisplayName("Should filter accounts by status and type")
    void shouldFilterByStatusAndType() throws Exception {

        when(accountService.filterAccounts(
                eq(AccountStatus.ACTIVE),
                eq(AccountType.CHECKING),
                any(Pageable.class))).thenReturn(createAccountPage());

        mockMvc.perform(
                get(BASE_URL + "/filter")
                        .param("status", "ACTIVE")
                        .param("accountType", "CHECKING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].status")
                        .value("ACTIVE"))
                .andExpect(jsonPath("$.data.content[0].accountType")
                        .value("CHECKING"));

        verify(accountService).filterAccounts(
                eq(AccountStatus.ACTIVE),
                eq(AccountType.CHECKING),
                any(Pageable.class));
    }

    @Test
    @DisplayName("Should support filtering without parameters")
    void shouldSupportEmptyFilters() throws Exception {

        when(accountService.filterAccounts(
                isNull(),
                isNull(),
                any(Pageable.class))).thenReturn(createAccountPage());

        mockMvc.perform(
                get(BASE_URL + "/filter"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)));

        verify(accountService).filterAccounts(
                isNull(),
                isNull(),
                any(Pageable.class));
    }

    @ParameterizedTest
    @CsvSource({
            "status,INVALID",
            "accountType,CREDIT"
    })
    @DisplayName("Should reject invalid filter values")
    void shouldRejectInvalidFilters(
            String parameter,
            String value) throws Exception {

        mockMvc.perform(
                get(BASE_URL + "/filter")
                        .param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_PARAMETER"));

        verifyNoInteractions(accountService);
    }

    // ==============================
    // Account Balance Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve account balance")
    void shouldRetrieveAccountBalance() throws Exception {

        AccountBalanceResponse balance = new AccountBalanceResponse(
                ACCOUNT_ID,
                ACCOUNT_NUMBER,
                new BigDecimal("1500.50"),
                "USD",
                AccountStatus.ACTIVE,
                TIMESTAMP);

        when(accountService.getAccountBalance(ACCOUNT_ID))
                .thenReturn(balance);

        mockMvc.perform(
                get(BASE_URL + "/{id}/balance", ACCOUNT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accountId")
                        .value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.data.accountNumber")
                        .value(ACCOUNT_NUMBER))
                .andExpect(jsonPath("$.data.balance").value(1500.50))
                .andExpect(jsonPath("$.data.currency").value("USD"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.updatedAt").exists());

        verify(accountService).getAccountBalance(ACCOUNT_ID);
    }

    @Test
    @DisplayName("Should return 404 for unknown account balance")
    void shouldRejectUnknownAccountBalance() throws Exception {

        when(accountService.getAccountBalance(ACCOUNT_ID))
                .thenThrow(
                        new ResourceNotFoundException(
                                "Account not found"));

        mockMvc.perform(
                get(BASE_URL + "/{id}/balance", ACCOUNT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    // ==============================
    // Account Status Update Tests
    // ==============================

    @Test
    @DisplayName("Should update account status")
    void shouldUpdateAccountStatus() throws Exception {

        when(accountService.updateAccountStatus(
                eq(ACCOUNT_ID),
                any(UpdateAccountStatusRequest.class))).thenReturn(
                        createAccountResponse(
                                AccountStatus.FROZEN,
                                1L));

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusRequest("FROZEN", 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Account status updated successfully"))
                .andExpect(jsonPath("$.data.status").value("FROZEN"))
                .andExpect(jsonPath("$.data.version").value(1));

        verify(accountService).updateAccountStatus(
                ACCOUNT_ID,
                new UpdateAccountStatusRequest(
                        AccountStatus.FROZEN,
                        0L));
    }

    @Test
    @DisplayName("Should reject missing account status")
    void shouldRejectMissingAccountStatus() throws Exception {

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "version": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.status").exists());

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject missing account version")
    void shouldRejectMissingVersion() throws Exception {

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "status": "FROZEN"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.version").exists());

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject negative account version")
    void shouldRejectNegativeVersion() throws Exception {

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusRequest("FROZEN", -1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.version").exists());

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject invalid account status")
    void shouldRejectInvalidAccountStatus() throws Exception {

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusRequest("SUSPENDED", 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("INVALID_REQUEST"));

        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Should reject stale account version")
    void shouldRejectStaleVersion() throws Exception {

        when(accountService.updateAccountStatus(
                eq(ACCOUNT_ID),
                any(UpdateAccountStatusRequest.class))).thenThrow(
                        new VersionConflictException(
                                "Account version is outdated"));

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusRequest("FROZEN", 0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("OPTIMISTIC_LOCK_CONFLICT"));
    }

    @Test
    @DisplayName("Should reject invalid status transition")
    void shouldRejectInvalidStatusTransition() throws Exception {

        when(accountService.updateAccountStatus(
                eq(ACCOUNT_ID),
                any(UpdateAccountStatusRequest.class))).thenThrow(
                        new BusinessRuleException(
                                "Invalid account status transition from CLOSED to ACTIVE"));

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusRequest("ACTIVE", 3)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    @DisplayName("Should reject closing account with nonzero balance")
    void shouldRejectClosingAccountWithBalance() throws Exception {

        when(accountService.updateAccountStatus(
                eq(ACCOUNT_ID),
                any(UpdateAccountStatusRequest.class))).thenThrow(
                        new BusinessRuleException(
                                "Account balance must be zero before closing"));

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusRequest("CLOSED", 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message")
                        .value("Account balance must be zero before closing"));
    }

    @Test
    @DisplayName("Should return 404 for unknown account status update")
    void shouldRejectUnknownAccountStatusUpdate() throws Exception {

        when(accountService.updateAccountStatus(
                eq(ACCOUNT_ID),
                any(UpdateAccountStatusRequest.class))).thenThrow(
                        new ResourceNotFoundException(
                                "Account not found"));

        mockMvc.perform(
                patch(BASE_URL + "/{id}/status", ACCOUNT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(statusRequest("FROZEN", 0)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    // ==============================
    // Unsupported Operations
    // ==============================

    @Test
    @DisplayName("Should not allow permanent account deletion")
    void shouldRejectAccountDeletion() throws Exception {

        mockMvc.perform(
                delete(BASE_URL + "/{id}", ACCOUNT_ID))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode")
                        .value("HTTP_405"));

        verifyNoInteractions(accountService);
    }
}