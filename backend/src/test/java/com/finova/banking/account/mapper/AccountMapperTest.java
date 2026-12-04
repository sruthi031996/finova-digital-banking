package com.finova.banking.account.mapper;

import com.finova.banking.account.dto.AccountBalanceResponse;
import com.finova.banking.account.dto.AccountResponse;
import com.finova.banking.account.dto.CreateAccountRequest;
import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.customer.entity.Customer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AccountMapperTest {

    private AccountMapper accountMapper;

    private static final UUID CUSTOMER_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID ACCOUNT_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    private static final String ACCOUNT_NUMBER = "100000000001";

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");

    private static final Instant UPDATED_AT = Instant.parse("2026-12-02T10:00:00Z");

    @BeforeEach
    void setUp() {

        accountMapper = new AccountMapper();
    }

    // ==============================
    // Test Data Helpers
    // ==============================

    private Customer createCustomer() {

        Customer customer = new Customer();

        customer.setId(CUSTOMER_ID);
        customer.setFirstName("Alex");
        customer.setLastName("Morgan");
        customer.setEmail("alex@example.com");

        return customer;
    }

    private Account createExistingAccount() {

        Account account = new Account();

        account.setId(ACCOUNT_ID);
        account.setCustomer(createCustomer());
        account.setAccountNumber(ACCOUNT_NUMBER);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("1500.50"));
        account.setCurrency("USD");
        account.setStatus(AccountStatus.ACTIVE);
        account.setCreatedAt(CREATED_AT);
        account.setUpdatedAt(UPDATED_AT);
        account.setVersion(2L);

        return account;
    }

    // ==============================
    // Request to Entity Tests
    // ==============================

    @ParameterizedTest
    @EnumSource(AccountType.class)
    @DisplayName("Should map account creation request to entity")
    void shouldMapRequestToEntity(AccountType accountType) {

        Customer customer = createCustomer();

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                accountType);

        Account account = accountMapper.toEntity(
                request,
                customer,
                ACCOUNT_NUMBER);

        assertThat(account.getCustomer())
                .isSameAs(customer);

        assertThat(account.getCustomer().getId())
                .isEqualTo(CUSTOMER_ID);

        assertThat(account.getAccountNumber())
                .isEqualTo(ACCOUNT_NUMBER);

        assertThat(account.getAccountType())
                .isEqualTo(accountType);
    }

    @Test
    @DisplayName("Should assign default account values")
    void shouldAssignDefaultAccountValues() {

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                AccountType.CHECKING);

        Account account = accountMapper.toEntity(
                request,
                createCustomer(),
                ACCOUNT_NUMBER);

        assertThat(account.getBalance())
                .isEqualByComparingTo("0.00");

        assertThat(account.getCurrency())
                .isEqualTo("USD");

        assertThat(account.getStatus())
                .isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should leave generated fields unset")
    void shouldLeaveGeneratedFieldsUnset() {

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                AccountType.SAVINGS);

        Account account = accountMapper.toEntity(
                request,
                createCustomer(),
                ACCOUNT_NUMBER);

        assertThat(account.getId()).isNull();
        assertThat(account.getCreatedAt()).isNull();
        assertThat(account.getUpdatedAt()).isNull();
        assertThat(account.getVersion()).isNull();
    }

    // ==============================
    // Entity to Response Tests
    // ==============================

    @Test
    @DisplayName("Should map entity to complete account response")
    void shouldMapEntityToAccountResponse() {

        Account account = createExistingAccount();

        AccountResponse response = accountMapper.toResponse(account);

        assertThat(response.id())
                .isEqualTo(ACCOUNT_ID);

        assertThat(response.customerId())
                .isEqualTo(CUSTOMER_ID);

        assertThat(response.accountNumber())
                .isEqualTo(ACCOUNT_NUMBER);

        assertThat(response.accountType())
                .isEqualTo(AccountType.SAVINGS);

        assertThat(response.balance())
                .isEqualByComparingTo("1500.50");

        assertThat(response.currency())
                .isEqualTo("USD");

        assertThat(response.status())
                .isEqualTo(AccountStatus.ACTIVE);

        assertThat(response.createdAt())
                .isEqualTo(CREATED_AT);

        assertThat(response.updatedAt())
                .isEqualTo(UPDATED_AT);

        assertThat(response.version())
                .isEqualTo(2L);
    }

    @ParameterizedTest
    @EnumSource(AccountStatus.class)
    @DisplayName("Should preserve account status in response")
    void shouldPreserveAccountStatus(AccountStatus status) {

        Account account = createExistingAccount();

        account.setStatus(status);

        if (status == AccountStatus.CLOSED) {
            account.setBalance(new BigDecimal("0.00"));
        }

        AccountResponse response = accountMapper.toResponse(account);

        assertThat(response.status())
                .isEqualTo(status);
    }

    // ==============================
    // Balance Response Tests
    // ==============================

    @Test
    @DisplayName("Should map entity to balance response")
    void shouldMapEntityToBalanceResponse() {

        Account account = createExistingAccount();

        AccountBalanceResponse response = accountMapper.toBalanceResponse(account);

        assertThat(response.accountId())
                .isEqualTo(ACCOUNT_ID);

        assertThat(response.accountNumber())
                .isEqualTo(ACCOUNT_NUMBER);

        assertThat(response.balance())
                .isEqualByComparingTo("1500.50");

        assertThat(response.currency())
                .isEqualTo("USD");

        assertThat(response.status())
                .isEqualTo(AccountStatus.ACTIVE);

        assertThat(response.updatedAt())
                .isEqualTo(UPDATED_AT);
    }

    @Test
    @DisplayName("Should preserve zero balance")
    void shouldPreserveZeroBalance() {

        Account account = createExistingAccount();

        account.setBalance(new BigDecimal("0.00"));

        AccountBalanceResponse response = accountMapper.toBalanceResponse(account);

        assertThat(response.balance())
                .isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Should preserve monetary precision")
    void shouldPreserveMonetaryPrecision() {

        Account account = createExistingAccount();

        account.setBalance(
                new BigDecimal("12345678901234567.89"));

        AccountBalanceResponse response = accountMapper.toBalanceResponse(account);

        assertThat(response.balance())
                .isEqualTo(
                        new BigDecimal("12345678901234567.89"));
    }
}