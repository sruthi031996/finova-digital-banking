package com.finova.banking.account.service;

import com.finova.banking.account.dto.AccountBalanceResponse;
import com.finova.banking.account.dto.AccountResponse;
import com.finova.banking.account.dto.CreateAccountRequest;
import com.finova.banking.account.dto.UpdateAccountStatusRequest;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;

import com.finova.banking.account.generator.AccountNumberGenerator;
import com.finova.banking.account.mapper.AccountMapper;
import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.repository.CustomerRepository;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.ResourceNotFoundException;
import com.finova.banking.common.exception.VersionConflictException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AccountNumberGenerator accountNumberGenerator;

    private AccountServiceImpl accountService;

    private AccountMapper accountMapper;

    private static final UUID CUSTOMER_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID ACCOUNT_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    private static final String ACCOUNT_NUMBER = "100000000001";

    private static final Pageable PAGEABLE = PageRequest.of(0, 10);

    @BeforeEach
    void setUp() {

        accountMapper = new AccountMapper();

        accountService = new AccountServiceImpl(
                accountRepository,
                customerRepository,
                accountMapper,
                accountNumberGenerator);
    }

    // ==============================
    // Test Data Helpers
    // ==============================

    private Customer createCustomer(
            CustomerStatus status) {

        Customer customer = new Customer();

        customer.setId(CUSTOMER_ID);
        customer.setFirstName("Alex");
        customer.setLastName("Morgan");
        customer.setEmail("alex@example.com");
        customer.setStatus(status);

        return customer;
    }

    private Account createExistingAccount() {

        Account account = new Account();

        account.setId(ACCOUNT_ID);

        account.setCustomer(
                createCustomer(CustomerStatus.ACTIVE));

        account.setAccountNumber(ACCOUNT_NUMBER);
        account.setAccountType(AccountType.CHECKING);
        account.setBalance(new BigDecimal("0.00"));
        account.setCurrency("USD");
        account.setStatus(AccountStatus.ACTIVE);

        account.setCreatedAt(
                Instant.parse("2026-12-01T10:00:00Z"));

        account.setUpdatedAt(
                Instant.parse("2026-12-01T10:00:00Z"));

        account.setVersion(0L);

        return account;
    }

    private Page<Account> createAccountPage(
            Account account) {

        return new PageImpl<>(
                List.of(account),
                PAGEABLE,
                1);
    }

    // ==============================
    // Create Account Tests
    // ==============================

    @ParameterizedTest
    @EnumSource(AccountType.class)
    @DisplayName("Should create account for active customer")
    void shouldCreateAccountForActiveCustomer(
            AccountType accountType) {

        Customer customer = createCustomer(CustomerStatus.ACTIVE);

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                accountType);

        when(customerRepository.findByIdForShare(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(accountNumberGenerator.generateAccountNumber())
                .thenReturn(ACCOUNT_NUMBER);

        when(accountRepository.saveAndFlush(any(Account.class)))
                .thenAnswer(invocation -> {

                    Account account = invocation.getArgument(0);

                    account.setId(ACCOUNT_ID);
                    account.setVersion(0L);
                    account.setCreatedAt(Instant.now());
                    account.setUpdatedAt(Instant.now());

                    return account;
                });

        AccountResponse response = accountService.createAccount(request);

        assertThat(response.id())
                .isEqualTo(ACCOUNT_ID);

        assertThat(response.customerId())
                .isEqualTo(CUSTOMER_ID);

        assertThat(response.accountNumber())
                .isEqualTo(ACCOUNT_NUMBER);

        assertThat(response.accountType())
                .isEqualTo(accountType);

        assertThat(response.balance())
                .isEqualByComparingTo("0.00");

        assertThat(response.currency())
                .isEqualTo("USD");

        assertThat(response.status())
                .isEqualTo(AccountStatus.ACTIVE);

        assertThat(response.version())
                .isEqualTo(0L);

        verify(customerRepository).findByIdForShare(CUSTOMER_ID);

        verify(accountNumberGenerator)
                .generateAccountNumber();

        verify(accountRepository)
                .saveAndFlush(any(Account.class));
    }

    @Test
    @DisplayName("Should reject account creation for unknown customer")
    void shouldRejectUnknownCustomer() {

        when(customerRepository.findByIdForShare(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                AccountType.CHECKING);

        assertThatThrownBy(
                () -> accountService.createAccount(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Customer not found");

        verifyNoInteractions(
                accountRepository,
                accountNumberGenerator);
    }

    @ParameterizedTest
    @EnumSource(value = CustomerStatus.class, names = { "INACTIVE", "SUSPENDED" })
    @DisplayName("Should reject nonactive customers")
    void shouldRejectNonactiveCustomers(
            CustomerStatus status) {

        Customer customer = createCustomer(status);

        when(customerRepository.findByIdForShare(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                AccountType.SAVINGS);

        assertThatThrownBy(
                () -> accountService.createAccount(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Only active customers can open accounts");

        verifyNoInteractions(
                accountRepository,
                accountNumberGenerator);
    }

    @Test
    @DisplayName("Should not save account when number generation fails")
    void shouldNotSaveAccountWhenGenerationFails() {

        when(customerRepository.findByIdForShare(CUSTOMER_ID))
                .thenReturn(Optional.of(
                        createCustomer(CustomerStatus.ACTIVE)));

        when(accountNumberGenerator.generateAccountNumber())
                .thenThrow(
                        new IllegalStateException(
                                "Unable to generate a valid account number"));

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                AccountType.CHECKING);

        assertThatThrownBy(
                () -> accountService.createAccount(request)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(accountRepository);
    }

    // ==============================
    // Retrieve Account by ID Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve account by ID")
    void shouldRetrieveAccountById() {

        Account account = createExistingAccount();

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccountById(ACCOUNT_ID);

        assertThat(response.id())
                .isEqualTo(ACCOUNT_ID);

        assertThat(response.accountNumber())
                .isEqualTo(ACCOUNT_NUMBER);
    }

    @Test
    @DisplayName("Should reject unknown account ID")
    void shouldRejectUnknownAccountId() {

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> accountService.getAccountById(ACCOUNT_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found");
    }

    // ==============================
    // Retrieve Account by Number Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve account by account number")
    void shouldRetrieveAccountByNumber() {

        Account account = createExistingAccount();

        when(accountRepository.findByAccountNumber(
                ACCOUNT_NUMBER)).thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccountByNumber(
                ACCOUNT_NUMBER);

        assertThat(response.id())
                .isEqualTo(ACCOUNT_ID);

        assertThat(response.accountNumber())
                .isEqualTo(ACCOUNT_NUMBER);
    }

    @Test
    @DisplayName("Should reject unknown account number")
    void shouldRejectUnknownAccountNumber() {

        when(accountRepository.findByAccountNumber(
                ACCOUNT_NUMBER)).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> accountService.getAccountByNumber(
                        ACCOUNT_NUMBER))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "12345678901",
            "1234567890123",
            "ABC123456789",
            "10000000000-"
    })
    @DisplayName("Should reject invalid account number format")
    void shouldRejectInvalidAccountNumber(
            String accountNumber) {

        assertThatThrownBy(
                () -> accountService.getAccountByNumber(
                        accountNumber))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Account number must contain exactly 12 digits");

        verifyNoInteractions(accountRepository);
    }

    // ==============================
    // Retrieve All Accounts Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve paginated accounts")
    void shouldRetrieveAllAccounts() {

        Account account = createExistingAccount();

        when(accountRepository.findAll(PAGEABLE))
                .thenReturn(createAccountPage(account));

        Page<AccountResponse> response = accountService.getAllAccounts(PAGEABLE);

        assertThat(response.getTotalElements())
                .isEqualTo(1);

        assertThat(response.getContent())
                .hasSize(1);

        assertThat(response.getContent().get(0).id())
                .isEqualTo(ACCOUNT_ID);
    }

    @Test
    @DisplayName("Should return empty page when no accounts exist")
    void shouldReturnEmptyAccountPage() {

        when(accountRepository.findAll(PAGEABLE))
                .thenReturn(Page.empty(PAGEABLE));

        Page<AccountResponse> response = accountService.getAllAccounts(PAGEABLE);

        assertThat(response.isEmpty()).isTrue();

        assertThat(response.getTotalElements())
                .isZero();
    }

    // ==============================
    // Retrieve Customer Accounts Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve accounts belonging to customer")
    void shouldRetrieveCustomerAccounts() {

        Account account = createExistingAccount();

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(account.getCustomer()));

        when(accountRepository.findByCustomer_Id(
                CUSTOMER_ID,
                PAGEABLE)).thenReturn(createAccountPage(account));

        Page<AccountResponse> response = accountService.getAccountsByCustomer(
                CUSTOMER_ID,
                PAGEABLE);

        assertThat(response.getTotalElements())
                .isEqualTo(1);

        assertThat(response.getContent().get(0).customerId())
                .isEqualTo(CUSTOMER_ID);
    }

    @Test
    @DisplayName("Should return empty page for customer without accounts")
    void shouldReturnEmptyCustomerAccounts() {

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(
                        createCustomer(CustomerStatus.ACTIVE)));

        when(accountRepository.findByCustomer_Id(
                CUSTOMER_ID,
                PAGEABLE)).thenReturn(Page.empty(PAGEABLE));

        Page<AccountResponse> response = accountService.getAccountsByCustomer(
                CUSTOMER_ID,
                PAGEABLE);

        assertThat(response.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("Should reject account retrieval for unknown customer")
    void shouldRejectUnknownCustomerAccountRetrieval() {

        when(customerRepository.findById(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> accountService.getAccountsByCustomer(
                        CUSTOMER_ID,
                        PAGEABLE))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Customer not found");

        verifyNoInteractions(accountRepository);
    }

    // ==============================
    // Account Filtering Tests
    // ==============================

    @Test
    @DisplayName("Should filter accounts by status")
    void shouldFilterByStatus() {

        Account account = createExistingAccount();

        account.setStatus(AccountStatus.FROZEN);

        when(accountRepository.findByStatus(
                AccountStatus.FROZEN,
                PAGEABLE)).thenReturn(createAccountPage(account));

        Page<AccountResponse> response = accountService.filterAccounts(
                AccountStatus.FROZEN,
                null,
                PAGEABLE);

        assertThat(response.getContent().get(0).status())
                .isEqualTo(AccountStatus.FROZEN);

        verify(accountRepository).findByStatus(
                AccountStatus.FROZEN,
                PAGEABLE);
    }

    @Test
    @DisplayName("Should filter accounts by account type")
    void shouldFilterByAccountType() {

        Account account = createExistingAccount();

        account.setAccountType(AccountType.SAVINGS);

        when(accountRepository.findByAccountType(
                AccountType.SAVINGS,
                PAGEABLE)).thenReturn(createAccountPage(account));

        Page<AccountResponse> response = accountService.filterAccounts(
                null,
                AccountType.SAVINGS,
                PAGEABLE);

        assertThat(response.getContent().get(0).accountType())
                .isEqualTo(AccountType.SAVINGS);
    }

    @Test
    @DisplayName("Should filter accounts by status and type")
    void shouldFilterByStatusAndType() {

        Account account = createExistingAccount();

        account.setAccountType(AccountType.SAVINGS);

        when(accountRepository.findByStatusAndAccountType(
                AccountStatus.ACTIVE,
                AccountType.SAVINGS,
                PAGEABLE)).thenReturn(createAccountPage(account));

        Page<AccountResponse> response = accountService.filterAccounts(
                AccountStatus.ACTIVE,
                AccountType.SAVINGS,
                PAGEABLE);

        AccountResponse result = response.getContent().get(0);

        assertThat(result.status())
                .isEqualTo(AccountStatus.ACTIVE);

        assertThat(result.accountType())
                .isEqualTo(AccountType.SAVINGS);
    }

    @Test
    @DisplayName("Should retrieve all accounts without filters")
    void shouldRetrieveAccountsWithoutFilters() {

        when(accountRepository.findAll(PAGEABLE))
                .thenReturn(
                        createAccountPage(
                                createExistingAccount()));

        Page<AccountResponse> response = accountService.filterAccounts(
                null,
                null,
                PAGEABLE);

        assertThat(response.getTotalElements())
                .isEqualTo(1);

        verify(accountRepository).findAll(PAGEABLE);
    }

    // ==============================
    // Account Balance Tests
    // ==============================

    @ParameterizedTest
    @ValueSource(strings = {
            "0.00",
            "1500.50",
            "12345678901234567.89"
    })
    @DisplayName("Should retrieve account balance accurately")
    void shouldRetrieveAccountBalance(
            String balance) {

        Account account = createExistingAccount();

        account.setBalance(new BigDecimal(balance));

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        AccountBalanceResponse response = accountService.getAccountBalance(ACCOUNT_ID);

        assertThat(response.accountId())
                .isEqualTo(ACCOUNT_ID);

        assertThat(response.balance())
                .isEqualTo(new BigDecimal(balance));

        assertThat(response.currency())
                .isEqualTo("USD");

        assertThat(response.accountNumber())
                .isEqualTo(ACCOUNT_NUMBER);
    }

    @Test
    @DisplayName("Should reject balance retrieval for unknown account")
    void shouldRejectUnknownAccountBalance() {

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> accountService.getAccountBalance(
                        ACCOUNT_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found");
    }

    // ==============================
    // Valid Status Transition Tests
    // ==============================

    @ParameterizedTest
    @CsvSource({
            "ACTIVE,FROZEN",
            "FROZEN,ACTIVE",
            "ACTIVE,CLOSED",
            "FROZEN,CLOSED"
    })
    @DisplayName("Should allow valid account status transitions")
    void shouldAllowValidStatusTransitions(
            AccountStatus currentStatus,
            AccountStatus requestedStatus) {

        Account account = createExistingAccount();

        account.setStatus(currentStatus);

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        when(accountRepository.saveAndFlush(any(Account.class)))
                .thenAnswer(invocation -> {

                    Account updated = invocation.getArgument(0);

                    updated.setVersion(1L);

                    return updated;
                });

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                requestedStatus,
                0L);

        AccountResponse response = accountService.updateAccountStatus(
                ACCOUNT_ID,
                request);

        assertThat(response.status())
                .isEqualTo(requestedStatus);

        assertThat(response.version())
                .isEqualTo(1L);

        verify(accountRepository)
                .saveAndFlush(account);
    }

    // ==============================
    // Invalid Status Transition Tests
    // ==============================

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = { "ACTIVE", "FROZEN" })
    @DisplayName("Should reject reopening closed accounts")
    void shouldRejectReopeningClosedAccount(
            AccountStatus requestedStatus) {

        Account account = createExistingAccount();

        account.setStatus(AccountStatus.CLOSED);

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                requestedStatus,
                0L);

        assertThatThrownBy(
                () -> accountService.updateAccountStatus(
                        ACCOUNT_ID,
                        request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Invalid account status transition from CLOSED to "
                                + requestedStatus);

        assertThat(account.getStatus())
                .isEqualTo(AccountStatus.CLOSED);

        verify(accountRepository, never())
                .saveAndFlush(any(Account.class));
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = { "ACTIVE", "FROZEN" })
    @DisplayName("Should reject closing account with nonzero balance")
    void shouldRejectClosingAccountWithBalance(
            AccountStatus currentStatus) {

        Account account = createExistingAccount();

        account.setStatus(currentStatus);

        account.setBalance(
                new BigDecimal("100.00"));

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                AccountStatus.CLOSED,
                0L);

        assertThatThrownBy(
                () -> accountService.updateAccountStatus(
                        ACCOUNT_ID,
                        request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(
                        "Account balance must be zero before closing");

        assertThat(account.getStatus())
                .isEqualTo(currentStatus);

        verify(accountRepository, never())
                .saveAndFlush(any(Account.class));
    }

    // ==============================
    // Idempotent Status Update Tests
    // ==============================

    @ParameterizedTest
    @EnumSource(AccountStatus.class)
    @DisplayName("Should not update account when status is unchanged")
    void shouldNotUpdateUnchangedStatus(
            AccountStatus status) {

        Account account = createExistingAccount();

        account.setStatus(status);

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                status,
                0L);

        AccountResponse response = accountService.updateAccountStatus(
                ACCOUNT_ID,
                request);

        assertThat(response.status())
                .isEqualTo(status);

        assertThat(response.version())
                .isEqualTo(0L);

        verify(accountRepository, never())
                .saveAndFlush(any(Account.class));
    }

    // ==============================
    // Optimistic Locking Tests
    // ==============================

    @Test
    @DisplayName("Should reject stale account version")
    void shouldRejectStaleAccountVersion() {

        Account account = createExistingAccount();

        account.setVersion(2L);

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                AccountStatus.FROZEN,
                0L);

        assertThatThrownBy(
                () -> accountService.updateAccountStatus(
                        ACCOUNT_ID,
                        request))
                .isInstanceOf(VersionConflictException.class)
                .hasMessage("Account version is outdated");

        assertThat(account.getStatus())
                .isEqualTo(AccountStatus.ACTIVE);

        verify(accountRepository, never())
                .saveAndFlush(any(Account.class));
    }

    @Test
    @DisplayName("Should reject stale version even when status is unchanged")
    void shouldRejectStaleVersionForUnchangedStatus() {

        Account account = createExistingAccount();

        account.setVersion(2L);

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                AccountStatus.ACTIVE,
                0L);

        assertThatThrownBy(
                () -> accountService.updateAccountStatus(
                        ACCOUNT_ID,
                        request))
                .isInstanceOf(VersionConflictException.class);

        verify(accountRepository, never())
                .saveAndFlush(any(Account.class));
    }

    @Test
    @DisplayName("Should reject status update for unknown account")
    void shouldRejectUnknownAccountStatusUpdate() {

        when(accountRepository.findById(ACCOUNT_ID))
                .thenReturn(Optional.empty());

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                AccountStatus.FROZEN,
                0L);

        assertThatThrownBy(
                () -> accountService.updateAccountStatus(
                        ACCOUNT_ID,
                        request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found");

        verify(accountRepository, never())
                .saveAndFlush(any(Account.class));
    }
}