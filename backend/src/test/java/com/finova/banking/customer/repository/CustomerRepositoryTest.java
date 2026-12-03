
package com.finova.banking.customer.repository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import jakarta.persistence.PersistenceContext;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CustomerRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private CustomerRepository customerRepository;
    @PersistenceContext
    private EntityManager entityManager;

    private Customer createCustomer(String email) {

        Customer customer = new Customer();

        customer.setFirstName("Alex");
        customer.setLastName("Morgan");
        customer.setEmail(email);
        customer.setPhoneNumber("+15550101234");
        customer.setDateOfBirth(
                LocalDate.of(1995, 5, 15));

        return customer;
    }

    @Test
    @DisplayName("Should save customer successfully")
    void shouldSaveCustomer() {

        Customer customer = createCustomer(
                "alex@example.com");

        Customer saved = customerRepository.saveAndFlush(customer);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getEmail())
                .isEqualTo("alex@example.com");
        assertThat(saved.getStatus())
                .isEqualTo(CustomerStatus.ACTIVE);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getVersion()).isEqualTo(0L);
    }

    @Test
    @DisplayName("Should find customer by ID")
    void shouldFindCustomerById() {

        Customer saved = customerRepository.saveAndFlush(
                createCustomer("find@example.com"));

        assertThat(customerRepository.findById(saved.getId()))
                .isPresent();
    }

    @Test
    @DisplayName("Should find customer by email ignoring case")
    void shouldFindCustomerByEmailIgnoringCase() {

        customerRepository.saveAndFlush(
                createCustomer("search@example.com"));

        assertThat(customerRepository.findByEmailIgnoreCase(
                "SEARCH@EXAMPLE.COM")).isPresent();
    }

    @Test
    @DisplayName("Should detect existing customer email")
    void shouldDetectExistingEmail() {

        customerRepository.saveAndFlush(
                createCustomer("existing@example.com"));

        assertThat(customerRepository.existsByEmailIgnoreCase(
                "EXISTING@example.com")).isTrue();
    }

    @Test
    @DisplayName("Should return empty for nonexistent email")
    void shouldReturnEmptyForUnknownEmail() {

        assertThat(customerRepository.findByEmailIgnoreCase(
                "unknown@example.com")).isEmpty();
    }

    @Test
    @DisplayName("Should reject duplicate email")
    void shouldRejectDuplicateEmail() {

        customerRepository.saveAndFlush(
                createCustomer("duplicate@example.com"));

        assertThatThrownBy(() -> customerRepository.saveAndFlush(
                createCustomer("duplicate@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should reject duplicate email regardless of case")
    void shouldRejectCaseInsensitiveDuplicateEmail() {

        customerRepository.saveAndFlush(
                createCustomer("alex@example.com"));

        assertThatThrownBy(() -> customerRepository.saveAndFlush(
                createCustomer("ALEX@EXAMPLE.COM")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should return paginated customer records")
    void shouldReturnPaginatedCustomers() {

        for (int i = 1; i <= 5; i++) {
            customerRepository.save(
                    createCustomer("customer" + i + "@example.com"));
        }

        customerRepository.flush();

        Page<Customer> page = customerRepository.findAll(
                PageRequest.of(
                        0, 2, Sort.by("email").ascending()));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.getTotalPages()).isEqualTo(3);
        assertThat(page.hasNext()).isTrue();

        assertThat(page.getContent().get(0).getEmail())
                .isEqualTo("customer1@example.com");
    }

    @Test
    @DisplayName("Should filter customers by status")
    void shouldFilterCustomersByStatus() {

        Customer active = createCustomer("active@example.com");

        Customer inactive = createCustomer("inactive@example.com");
        inactive.setStatus(CustomerStatus.INACTIVE);

        customerRepository.saveAndFlush(active);
        customerRepository.saveAndFlush(inactive);

        Page<Customer> result = customerRepository.findByStatus(
                CustomerStatus.ACTIVE,
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);

        assertThat(result.getContent())
                .allMatch(customer -> customer.getStatus() == CustomerStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should search customers by partial last name")
    void shouldSearchCustomersByLastName() {

        Customer first = createCustomer("first@example.com");
        first.setLastName("Morgan");

        Customer second = createCustomer("second@example.com");
        second.setLastName("Smith");

        customerRepository.saveAndFlush(first);
        customerRepository.saveAndFlush(second);

        Page<Customer> result = customerRepository.findByLastNameContainingIgnoreCase(
                "MOR",
                PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);

        assertThat(result.getContent().get(0).getLastName())
                .isEqualTo("Morgan");
    }

    @Test
    @DisplayName("Should reject update using stale customer version")
    void shouldRejectStaleCustomerUpdate() {

        Customer original = customerRepository.saveAndFlush(
                createCustomer("locking@example.com"));

        entityManager.clear();

        Customer staleCustomer = entityManager.find(
                Customer.class, original.getId());

        entityManager.detach(staleCustomer);

        Customer currentCustomer = entityManager.find(
                Customer.class, original.getId());

        currentCustomer.setFirstName("Updated");
        entityManager.flush();

        assertThat(currentCustomer.getVersion())
                .isEqualTo(1L);

        entityManager.clear();

        staleCustomer.setFirstName("Stale Update");

        assertThatThrownBy(() -> {
            entityManager.merge(staleCustomer);
            entityManager.flush();
        }).isInstanceOf(OptimisticLockException.class);
    }

}
