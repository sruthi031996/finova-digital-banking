package com.finova.banking.account.integration;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.repository.CustomerRepository;

import com.jayway.jsonpath.JsonPath;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AccountIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    private static final String ACCOUNT_URL = "/api/v1/accounts";

    private static final String CUSTOMER_URL = "/api/v1/customers";

    private RequestPostProcessor banker() {
        Role role = new Role();
        role.setName(RoleName.BANKER);
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("banker@example.com");
        user.setPasswordHash("test-password-hash");
        user.setEnabled(true);
        user.setAccountNonLocked(true);
        user.addRole(role);
        FinovaUserPrincipal principal = new FinovaUserPrincipal(user);
        return authentication(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
    }

    @BeforeEach
    void setUp() {

        // Delete child records before parent records
        accountRepository.deleteAll();
        customerRepository.deleteAll();
    }

    // ==============================
    // Test Data Helpers
    // ==============================

    private UUID createCustomer() throws Exception {

        String email = UUID.randomUUID() + "@example.com";

        String request = """
                {
                    "firstName": "Alex",
                    "lastName": "Morgan",
                    "email": "%s",
                    "phoneNumber": "+15550101234",
                    "dateOfBirth": "1995-05-15"
                }
                """.formatted(email);

        String response = mockMvc.perform(
                post(CUSTOMER_URL).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String customerId = JsonPath.read(response, "$.data.id");

        return UUID.fromString(customerId);
    }

    private String accountRequest(
            UUID customerId,
            AccountType accountType) {

        return """
                {
                    "customerId": "%s",
                    "accountType": "%s"
                }
                """.formatted(customerId, accountType);
    }

    private UUID createAccount(
            UUID customerId,
            AccountType accountType) throws Exception {

        String response = mockMvc.perform(
                post(ACCOUNT_URL).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                accountRequest(
                                        customerId,
                                        accountType)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String accountId = JsonPath.read(response, "$.data.id");

        return UUID.fromString(accountId);
    }

    private Account findAccount(UUID accountId) {

        return accountRepository.findById(accountId)
                .orElseThrow();
    }

    private String statusRequest(
            AccountStatus status,
            long version) {

        return """
                {
                    "status": "%s",
                    "version": %d
                }
                """.formatted(status, version);
    }

    private void updateAccountStatus(
            UUID accountId,
            AccountStatus accountStatus,
            long version) throws Exception {

        mockMvc.perform(
                patch(
                        ACCOUNT_URL + "/{id}/status",
                        accountId).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                statusRequest(
                                        accountStatus,
                                        version)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status")
                        .value(accountStatus.name()));
    }

    // ==============================
    // Account Creation Tests
    // ==============================

    @ParameterizedTest
    @EnumSource(AccountType.class)
    @DisplayName("Should create and persist account")
    void shouldCreateAndPersistAccount(
            AccountType accountType) throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                accountType);

        Account account = findAccount(accountId);

        assertThat(account.getId())
                .isEqualTo(accountId);

        assertThat(account.getCustomer().getId())
                .isEqualTo(customerId);

        assertThat(account.getAccountNumber())
                .matches("[0-9]{12}");

        assertThat(account.getAccountType())
                .isEqualTo(accountType);

        assertThat(account.getBalance())
                .isEqualByComparingTo("0.00");

        assertThat(account.getCurrency())
                .isEqualTo("USD");

        assertThat(account.getStatus())
                .isEqualTo(AccountStatus.ACTIVE);

        assertThat(account.getVersion())
                .isEqualTo(0L);

        assertThat(account.getCreatedAt()).isNotNull();
        assertThat(account.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should generate unique account numbers")
    void shouldGenerateUniqueAccountNumbers()
            throws Exception {

        UUID customerId = createCustomer();

        UUID firstAccountId = createAccount(
                customerId,
                AccountType.CHECKING);

        UUID secondAccountId = createAccount(
                customerId,
                AccountType.SAVINGS);

        Account first = findAccount(firstAccountId);
        Account second = findAccount(secondAccountId);

        assertThat(first.getAccountNumber())
                .isNotEqualTo(second.getAccountNumber());

        assertThat(accountRepository.count())
                .isEqualTo(2);
    }

    @Test
    @DisplayName("Should reject account creation for unknown customer")
    void shouldRejectUnknownCustomer()
            throws Exception {

        mockMvc.perform(
                post(ACCOUNT_URL).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                accountRequest(
                                        UUID.randomUUID(),
                                        AccountType.CHECKING)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));

        assertThat(accountRepository.count()).isZero();
    }

    @ParameterizedTest
    @EnumSource(value = CustomerStatus.class, names = { "INACTIVE", "SUSPENDED" })
    @DisplayName("Should reject account creation for nonactive customer")
    void shouldRejectNonactiveCustomer(
            CustomerStatus customerStatus) throws Exception {

        UUID customerId = createCustomer();

        Customer customer = customerRepository
                .findById(customerId)
                .orElseThrow();

        customer.setStatus(customerStatus);

        customerRepository.saveAndFlush(customer);

        mockMvc.perform(
                post(ACCOUNT_URL).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                accountRequest(
                                        customerId,
                                        AccountType.SAVINGS)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));

        assertThat(accountRepository.count()).isZero();
    }

    // ==============================
    // Account Retrieval Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve persisted account by ID")
    void shouldRetrieveAccountById()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.CHECKING);

        mockMvc.perform(
                get(ACCOUNT_URL + "/{id}", accountId).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id")
                        .value(accountId.toString()))
                .andExpect(jsonPath("$.data.customerId")
                        .value(customerId.toString()))
                .andExpect(jsonPath("$.data.status")
                        .value("ACTIVE"));
    }

    @Test
    @DisplayName("Should retrieve account by generated account number")
    void shouldRetrieveAccountByNumber()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.SAVINGS);

        String accountNumber = findAccount(accountId).getAccountNumber();

        mockMvc.perform(
                get(
                        ACCOUNT_URL + "/number/{accountNumber}",
                        accountNumber).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id")
                        .value(accountId.toString()))
                .andExpect(jsonPath("$.data.accountNumber")
                        .value(accountNumber));
    }

    @Test
    @DisplayName("Should return 404 for unknown account")
    void shouldRejectUnknownAccount()
            throws Exception {

        mockMvc.perform(
                get(
                        ACCOUNT_URL + "/{id}",
                        UUID.randomUUID()).with(banker()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode")
                        .value("RESOURCE_NOT_FOUND"));
    }

    // ==============================
    // Pagination and Filtering Tests
    // ==============================

    @Test
    @DisplayName("Should paginate and sort persisted accounts")
    void shouldPaginateAccounts()
            throws Exception {

        UUID customerId = createCustomer();

        UUID firstId = createAccount(
                customerId,
                AccountType.CHECKING);

        UUID secondId = createAccount(
                customerId,
                AccountType.SAVINGS);

        createAccount(
                customerId,
                AccountType.CHECKING);

        mockMvc.perform(
                get(ACCOUNT_URL).with(banker())
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortBy", "accountNumber")
                        .param("sortDirection", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements")
                        .value(3))
                .andExpect(jsonPath("$.data.totalPages")
                        .value(2))
                .andExpect(jsonPath("$.data.content.length()")
                        .value(2))
                .andExpect(jsonPath("$.data.content[0].id")
                        .value(firstId.toString()))
                .andExpect(jsonPath("$.data.content[1].id")
                        .value(secondId.toString()))
                .andExpect(jsonPath("$.data.last")
                        .value(false));
    }

    @Test
    @DisplayName("Should isolate accounts belonging to different customers")
    void shouldIsolateCustomerAccounts()
            throws Exception {

        UUID firstCustomerId = createCustomer();
        UUID secondCustomerId = createCustomer();

        createAccount(
                firstCustomerId,
                AccountType.CHECKING);

        createAccount(
                firstCustomerId,
                AccountType.SAVINGS);

        createAccount(
                secondCustomerId,
                AccountType.CHECKING);

        mockMvc.perform(
                get(
                        ACCOUNT_URL + "/customer/{customerId}",
                        firstCustomerId).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements")
                        .value(2))
                .andExpect(jsonPath("$.data.content[0].customerId")
                        .value(firstCustomerId.toString()))
                .andExpect(jsonPath("$.data.content[1].customerId")
                        .value(firstCustomerId.toString()));
    }

    @Test
    @DisplayName("Should filter accounts by status and type")
    void shouldFilterAccounts()
            throws Exception {

        UUID customerId = createCustomer();

        createAccount(
                customerId,
                AccountType.CHECKING);

        UUID activeSavingsId = createAccount(
                customerId,
                AccountType.SAVINGS);

        UUID frozenSavingsId = createAccount(
                customerId,
                AccountType.SAVINGS);

        updateAccountStatus(
                frozenSavingsId,
                AccountStatus.FROZEN,
                0L);

        mockMvc.perform(
                get(ACCOUNT_URL + "/filter").with(banker())
                        .param("status", "ACTIVE")
                        .param("accountType", "SAVINGS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements")
                        .value(1))
                .andExpect(jsonPath("$.data.content[0].id")
                        .value(activeSavingsId.toString()))
                .andExpect(jsonPath("$.data.content[0].status")
                        .value("ACTIVE"))
                .andExpect(jsonPath("$.data.content[0].accountType")
                        .value("SAVINGS"));
    }

    // ==============================
    // Account Balance Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve initial zero balance")
    void shouldRetrieveInitialBalance()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.CHECKING);

        mockMvc.perform(
                get(
                        ACCOUNT_URL + "/{id}/balance",
                        accountId).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountId")
                        .value(accountId.toString()))
                .andExpect(jsonPath("$.data.balance")
                        .value(0.0))
                .andExpect(jsonPath("$.data.currency")
                        .value("USD"));
    }

    @Test
    @DisplayName("Should retrieve persisted balance accurately")
    void shouldRetrievePersistedBalance()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.SAVINGS);

        Account account = findAccount(accountId);

        account.setBalance(new BigDecimal("1500.50"));

        accountRepository.saveAndFlush(account);

        mockMvc.perform(
                get(
                        ACCOUNT_URL + "/{id}/balance",
                        accountId).with(banker()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance")
                        .value(1500.50));

        assertThat(findAccount(accountId).getBalance())
                .isEqualByComparingTo("1500.50");
    }

    // ==============================
    // Account Status Tests
    // ==============================

    @Test
    @DisplayName("Should persist account status and increment version")
    void shouldPersistAccountStatus()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.CHECKING);

        updateAccountStatus(
                accountId,
                AccountStatus.FROZEN,
                0L);

        Account account = findAccount(accountId);

        assertThat(account.getStatus())
                .isEqualTo(AccountStatus.FROZEN);

        assertThat(account.getVersion())
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("Should reject stale version without modifying database")
    void shouldRejectStaleVersion()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.CHECKING);

        updateAccountStatus(
                accountId,
                AccountStatus.FROZEN,
                0L);

        mockMvc.perform(
                patch(
                        ACCOUNT_URL + "/{id}/status",
                        accountId).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                statusRequest(
                                        AccountStatus.ACTIVE,
                                        0L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode")
                        .value("OPTIMISTIC_LOCK_CONFLICT"));

        Account account = findAccount(accountId);

        assertThat(account.getStatus())
                .isEqualTo(AccountStatus.FROZEN);

        assertThat(account.getVersion())
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("Should reject closing account with nonzero balance")
    void shouldRejectClosingAccountWithBalance()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.SAVINGS);

        Account account = findAccount(accountId);

        account.setBalance(new BigDecimal("100.00"));

        Account savedAccount = accountRepository.saveAndFlush(account);

        long currentVersion = savedAccount.getVersion();

        mockMvc.perform(
                patch(
                        ACCOUNT_URL + "/{id}/status",
                        accountId).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                statusRequest(
                                        AccountStatus.CLOSED,
                                        currentVersion)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));

        Account persistedAccount = findAccount(accountId);

        assertThat(persistedAccount.getStatus())
                .isEqualTo(AccountStatus.ACTIVE);

        assertThat(persistedAccount.getBalance())
                .isEqualByComparingTo("100.00");

        assertThat(persistedAccount.getVersion())
                .isEqualTo(currentVersion);
    }

    @Test
    @DisplayName("Should reject reopening closed account")
    void shouldRejectReopeningClosedAccount()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.CHECKING);

        updateAccountStatus(
                accountId,
                AccountStatus.CLOSED,
                0L);

        mockMvc.perform(
                patch(
                        ACCOUNT_URL + "/{id}/status",
                        accountId).with(banker())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                statusRequest(
                                        AccountStatus.ACTIVE,
                                        1L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode")
                        .value("BUSINESS_RULE_VIOLATION"));

        assertThat(findAccount(accountId).getStatus())
                .isEqualTo(AccountStatus.CLOSED);

        assertThat(findAccount(accountId).getVersion())
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("Should preserve version for unchanged status")
    void shouldPreserveVersionForUnchangedStatus()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.CHECKING);

        updateAccountStatus(
                accountId,
                AccountStatus.ACTIVE,
                0L);

        assertThat(findAccount(accountId).getVersion())
                .isEqualTo(0L);
    }

    // ==============================
    // Complete Account Lifecycle
    // ==============================

    @Test
    @DisplayName("Should complete full account lifecycle")
    void shouldCompleteAccountLifecycle()
            throws Exception {

        UUID customerId = createCustomer();

        UUID accountId = createAccount(
                customerId,
                AccountType.CHECKING);

        assertThat(findAccount(accountId).getStatus())
                .isEqualTo(AccountStatus.ACTIVE);

        updateAccountStatus(
                accountId,
                AccountStatus.FROZEN,
                0L);

        assertThat(findAccount(accountId).getVersion())
                .isEqualTo(1L);

        updateAccountStatus(
                accountId,
                AccountStatus.ACTIVE,
                1L);

        assertThat(findAccount(accountId).getVersion())
                .isEqualTo(2L);

        updateAccountStatus(
                accountId,
                AccountStatus.CLOSED,
                2L);

        Account finalAccount = findAccount(accountId);

        assertThat(finalAccount.getStatus())
                .isEqualTo(AccountStatus.CLOSED);

        assertThat(finalAccount.getVersion())
                .isEqualTo(3L);

        assertThat(finalAccount.getBalance())
                .isEqualByComparingTo("0.00");

        assertThat(accountRepository.count())
                .isEqualTo(1);
    }
}
