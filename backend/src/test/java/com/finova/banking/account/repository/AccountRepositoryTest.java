package com.finova.banking.account.repository;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.repository.CustomerRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.OptimisticLockException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AccountRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @PersistenceContext
    private EntityManager entityManager;

    // ==============================
    // Test Data Helpers
    // ==============================

    private Customer createCustomer(String email) {

        Customer customer = new Customer();

        customer.setFirstName("Alex");
        customer.setLastName("Morgan");
        customer.setEmail(email);
        customer.setPhoneNumber("+15550101234");
        customer.setDateOfBirth(
                LocalDate.of(1995, 5, 15));

        return customerRepository.saveAndFlush(customer);
    }

    private Account createAccount(
            Customer customer,
            String accountNumber,
            AccountType accountType) {

        Account account = new Account();

        account.setCustomer(customer);
        account.setAccountNumber(accountNumber);
        account.setAccountType(accountType);

        return account;
    }

    // ==============================
    // Account Persistence Tests
    // ==============================

    @Test
    @DisplayName("Should save account with default values")
    void shouldSaveAccountWithDefaultValues() {

        Customer customer = createCustomer("account1@example.com");

        Account account = createAccount(
                customer,
                "100000000001",
                AccountType.CHECKING);

        Account savedAccount = accountRepository.saveAndFlush(account);

        assertThat(savedAccount.getId()).isNotNull();

        assertThat(savedAccount.getAccountNumber())
                .isEqualTo("100000000001");

        assertThat(savedAccount.getAccountType())
                .isEqualTo(AccountType.CHECKING);

        assertThat(savedAccount.getBalance())
                .isEqualByComparingTo("0.00");

        assertThat(savedAccount.getCurrency())
                .isEqualTo("USD");

        assertThat(savedAccount.getStatus())
                .isEqualTo(AccountStatus.ACTIVE);

        assertThat(savedAccount.getVersion())
                .isEqualTo(0L);

        assertThat(savedAccount.getCreatedAt())
                .isNotNull();

        assertThat(savedAccount.getUpdatedAt())
                .isNotNull();
    }

    @Test
    @DisplayName("Should retrieve account by ID")
    void shouldRetrieveAccountById() {

        Customer customer = createCustomer("account2@example.com");

        Account savedAccount = accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000002",
                        AccountType.SAVINGS));

        entityManager.clear();

        Optional<Account> result = accountRepository.findById(
                savedAccount.getId());

        assertThat(result).isPresent();

        assertThat(result.get().getAccountNumber())
                .isEqualTo("100000000002");
    }

    @Test
    @DisplayName("Should maintain customer relationship")
    void shouldMaintainCustomerRelationship() {

        Customer customer = createCustomer("relationship@example.com");

        Account savedAccount = accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000003",
                        AccountType.CHECKING));

        entityManager.clear();

        Account retrievedAccount = accountRepository.findById(
                savedAccount.getId()).orElseThrow();

        assertThat(retrievedAccount.getCustomer().getId())
                .isEqualTo(customer.getId());

        assertThat(retrievedAccount.getCustomer().getEmail())
                .isEqualTo("relationship@example.com");
    }

    // ==============================
    // Account Number Tests
    // ==============================

    @Test
    @DisplayName("Should find account by account number")
    void shouldFindAccountByAccountNumber() {

        Customer customer = createCustomer("number@example.com");

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000004",
                        AccountType.CHECKING));

        Optional<Account> result = accountRepository.findByAccountNumber(
                "100000000004");

        assertThat(result).isPresent();

        assertThat(result.get().getAccountNumber())
                .isEqualTo("100000000004");
    }

    @Test
    @DisplayName("Should return empty for unknown account number")
    void shouldReturnEmptyForUnknownAccountNumber() {

        Optional<Account> result = accountRepository.findByAccountNumber(
                "999999999999");

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should check whether account number exists")
    void shouldCheckWhetherAccountNumberExists() {

        Customer customer = createCustomer("exists@example.com");

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000005",
                        AccountType.SAVINGS));

        assertThat(
                accountRepository.existsByAccountNumber(
                        "100000000005"))
                .isTrue();

        assertThat(
                accountRepository.existsByAccountNumber(
                        "999999999999"))
                .isFalse();
    }

    @Test
    @DisplayName("Should reject duplicate account numbers")
    void shouldRejectDuplicateAccountNumbers() {

        Customer customer = createCustomer("duplicate@example.com");

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000006",
                        AccountType.CHECKING));

        Account duplicate = createAccount(
                customer,
                "100000000006",
                AccountType.SAVINGS);

        assertThatThrownBy(
                () -> accountRepository.saveAndFlush(duplicate)).isInstanceOf(
                        DataIntegrityViolationException.class);
    }

    // ==============================
    // Customer Account Tests
    // ==============================

    @Test
    @DisplayName("Should retrieve accounts belonging to customer")
    void shouldRetrieveAccountsByCustomer() {

        Customer customer1 = createCustomer("owner1@example.com");

        Customer customer2 = createCustomer("owner2@example.com");

        accountRepository.saveAndFlush(
                createAccount(
                        customer1,
                        "100000000007",
                        AccountType.CHECKING));

        accountRepository.saveAndFlush(
                createAccount(
                        customer1,
                        "100000000008",
                        AccountType.SAVINGS));

        accountRepository.saveAndFlush(
                createAccount(
                        customer2,
                        "100000000009",
                        AccountType.CHECKING));

        Page<Account> result = accountRepository.findByCustomer_Id(
                customer1.getId(),
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements())
                .isEqualTo(2);

        assertThat(result.getContent())
                .extracting(Account::getAccountNumber)
                .containsExactlyInAnyOrder(
                        "100000000007",
                        "100000000008");
    }

    @Test
    @DisplayName("Should count accounts belonging to customer")
    void shouldCountCustomerAccounts() {

        Customer customer = createCustomer("count@example.com");

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000010",
                        AccountType.CHECKING));

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000011",
                        AccountType.SAVINGS));

        assertThat(
                accountRepository.countByCustomer_Id(
                        customer.getId()))
                .isEqualTo(2);
    }

    // ==============================
    // Filtering Tests
    // ==============================

    @Test
    @DisplayName("Should filter accounts by status")
    void shouldFilterAccountsByStatus() {

        Customer customer = createCustomer("status@example.com");

        Account active = createAccount(
                customer,
                "100000000012",
                AccountType.CHECKING);

        Account frozen = createAccount(
                customer,
                "100000000013",
                AccountType.SAVINGS);

        frozen.setStatus(AccountStatus.FROZEN);

        accountRepository.saveAndFlush(active);
        accountRepository.saveAndFlush(frozen);

        Page<Account> result = accountRepository.findByStatus(
                AccountStatus.FROZEN,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements())
                .isEqualTo(1);

        assertThat(result.getContent().get(0).getStatus())
                .isEqualTo(AccountStatus.FROZEN);
    }

    @Test
    @DisplayName("Should filter accounts by account type")
    void shouldFilterAccountsByType() {

        Customer customer = createCustomer("type@example.com");

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000014",
                        AccountType.CHECKING));

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000015",
                        AccountType.SAVINGS));

        Page<Account> result = accountRepository.findByAccountType(
                AccountType.SAVINGS,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements())
                .isEqualTo(1);

        assertThat(result.getContent().get(0).getAccountType())
                .isEqualTo(AccountType.SAVINGS);
    }

    @Test
    @DisplayName("Should filter by status and account type")
    void shouldFilterByStatusAndType() {

        Customer customer = createCustomer("combined@example.com");

        Account activeSavings = createAccount(
                customer,
                "100000000016",
                AccountType.SAVINGS);

        Account frozenSavings = createAccount(
                customer,
                "100000000017",
                AccountType.SAVINGS);

        frozenSavings.setStatus(AccountStatus.FROZEN);

        Account activeChecking = createAccount(
                customer,
                "100000000018",
                AccountType.CHECKING);

        accountRepository.saveAndFlush(activeSavings);
        accountRepository.saveAndFlush(frozenSavings);
        accountRepository.saveAndFlush(activeChecking);

        Page<Account> result = accountRepository.findByStatusAndAccountType(
                AccountStatus.ACTIVE,
                AccountType.SAVINGS,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements())
                .isEqualTo(1);

        assertThat(result.getContent().get(0).getAccountNumber())
                .isEqualTo("100000000016");
    }

    @Test
    @DisplayName("Should filter accounts by customer and status")
    void shouldFilterByCustomerAndStatus() {

        Customer customer1 = createCustomer("filter1@example.com");

        Customer customer2 = createCustomer("filter2@example.com");

        Account active = createAccount(
                customer1,
                "100000000019",
                AccountType.CHECKING);

        Account frozen = createAccount(
                customer1,
                "100000000020",
                AccountType.SAVINGS);

        frozen.setStatus(AccountStatus.FROZEN);

        accountRepository.saveAndFlush(active);
        accountRepository.saveAndFlush(frozen);

        accountRepository.saveAndFlush(
                createAccount(
                        customer2,
                        "100000000021",
                        AccountType.CHECKING));

        Page<Account> result = accountRepository.findByCustomer_IdAndStatus(
                customer1.getId(),
                AccountStatus.ACTIVE,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements())
                .isEqualTo(1);

        assertThat(result.getContent().get(0).getAccountNumber())
                .isEqualTo("100000000019");
    }

    // ==============================
    // Pagination and Sorting
    // ==============================

    @Test
    @DisplayName("Should support pagination and sorting")
    void shouldSupportPaginationAndSorting() {

        Customer customer = createCustomer("pagination@example.com");

        for (int i = 1; i <= 5; i++) {

            accountRepository.saveAndFlush(
                    createAccount(
                            customer,
                            String.format("200000000%03d", i),
                            AccountType.CHECKING));
        }

        Pageable pageable = PageRequest.of(
                0,
                2,
                Sort.by("accountNumber").ascending());

        Page<Account> result = accountRepository.findByCustomer_Id(
                customer.getId(),
                pageable);

        assertThat(result.getTotalElements())
                .isEqualTo(5);

        assertThat(result.getTotalPages())
                .isEqualTo(3);

        assertThat(result.getContent())
                .hasSize(2);

        assertThat(result.getContent())
                .extracting(Account::getAccountNumber)
                .containsExactly(
                        "200000000001",
                        "200000000002");
    }

    // ==============================
    // Database Constraint Tests
    // ==============================

    @Test
    @DisplayName("Should reject negative account balance")
    void shouldRejectNegativeBalance() {

        Customer customer = createCustomer("negative@example.com");

        Account account = createAccount(
                customer,
                "100000000022",
                AccountType.CHECKING);

        account.setBalance(
                new BigDecimal("-100.00"));

        assertThatThrownBy(
                () -> accountRepository.saveAndFlush(account)).isInstanceOf(
                        DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should reject unsupported currency")
    void shouldRejectUnsupportedCurrency() {

        Customer customer = createCustomer("currency@example.com");

        Account account = createAccount(
                customer,
                "100000000023",
                AccountType.SAVINGS);

        account.setCurrency("EUR");

        assertThatThrownBy(
                () -> accountRepository.saveAndFlush(account)).isInstanceOf(
                        DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should reject invalid account number format")
    void shouldRejectInvalidAccountNumberFormat() {

        Customer customer = createCustomer("invalidnumber@example.com");

        Account account = createAccount(
                customer,
                "ABC123456789",
                AccountType.CHECKING);

        assertThatThrownBy(
                () -> accountRepository.saveAndFlush(account)).isInstanceOf(
                        DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should reject closed account with nonzero balance")
    void shouldRejectClosedAccountWithNonzeroBalance() {

        Customer customer = createCustomer("closedbalance@example.com");

        Account account = createAccount(
                customer,
                "100000000024",
                AccountType.SAVINGS);

        account.setStatus(AccountStatus.CLOSED);

        account.setBalance(
                new BigDecimal("500.00"));

        assertThatThrownBy(
                () -> accountRepository.saveAndFlush(account)).isInstanceOf(
                        DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should prevent deletion of customer owning accounts")
    void shouldPreventCustomerDeletion() {

        Customer customer = createCustomer("delete@example.com");

        accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000025",
                        AccountType.CHECKING));

        entityManager.clear();

        assertThatThrownBy(() -> {

            customerRepository.deleteById(customer.getId());
            customerRepository.flush();

        }).isInstanceOf(
                DataIntegrityViolationException.class);
    }

    // ==============================
    // Optimistic Locking Tests
    // ==============================

    @Test
    @DisplayName("Should increment version after account update")
    void shouldIncrementVersionAfterUpdate() {

        Customer customer = createCustomer("version@example.com");

        Account account = accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000026",
                        AccountType.CHECKING));

        assertThat(account.getVersion())
                .isEqualTo(0L);

        account.setStatus(AccountStatus.FROZEN);

        Account updatedAccount = accountRepository.saveAndFlush(account);

        assertThat(updatedAccount.getVersion())
                .isEqualTo(1L);

        assertThat(updatedAccount.getStatus())
                .isEqualTo(AccountStatus.FROZEN);
    }

    @Test
    @DisplayName("Should reject update using stale account version")
    void shouldRejectStaleAccountUpdate() {

        Customer customer = createCustomer("locking@example.com");

        Account original = accountRepository.saveAndFlush(
                createAccount(
                        customer,
                        "100000000027",
                        AccountType.SAVINGS));

        entityManager.clear();

        Account staleAccount = entityManager.find(
                Account.class,
                original.getId());

        entityManager.detach(staleAccount);

        Account currentAccount = entityManager.find(
                Account.class,
                original.getId());

        currentAccount.setStatus(AccountStatus.FROZEN);

        entityManager.flush();

        assertThat(currentAccount.getVersion())
                .isEqualTo(1L);

        entityManager.clear();

        staleAccount.setStatus(AccountStatus.CLOSED);

        assertThatThrownBy(() -> {

            entityManager.merge(staleAccount);
            entityManager.flush();

        }).isInstanceOf(
                OptimisticLockException.class);
    }
}