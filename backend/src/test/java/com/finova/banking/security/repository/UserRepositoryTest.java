package com.finova.banking.security.repository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.repository.CustomerRepository;
import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User createUser(String email) {

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("test-only-password-hash");

        return user;
    }

    private Customer createCustomer() {

        Customer customer = new Customer();

        customer.setFirstName("Emma");
        customer.setLastName("Wilson");
        customer.setEmail(UUID.randomUUID() + "@example.com");
        customer.setPhoneNumber("+14695550123");
        customer.setDateOfBirth(LocalDate.of(1990, 5, 15));

        return customerRepository.saveAndFlush(customer);
    }

    @Test
    void shouldSaveUser() {

        User user = userRepository.saveAndFlush(
                createUser("user@example.com"));

        assertThat(user.getId()).isNotNull();
        assertThat(user.isEnabled()).isTrue();
        assertThat(user.isAccountNonLocked()).isTrue();
        assertThat(user.getCreatedAt()).isNotNull();
        assertThat(user.getUpdatedAt()).isNotNull();
        assertThat(user.getVersion()).isZero();
    }

    @Test
    void shouldFindUserByEmailIgnoringCase() {

        userRepository.saveAndFlush(
                createUser("user@example.com"));

        assertThat(
                userRepository.findByEmailIgnoreCase(
                        "USER@EXAMPLE.COM"))
                .isPresent();
    }

    @Test
    void shouldDetectExistingEmailIgnoringCase() {

        userRepository.saveAndFlush(
                createUser("user@example.com"));

        assertThat(
                userRepository.existsByEmailIgnoreCase(
                        "USER@example.com"))
                .isTrue();
    }

    @Test
    void shouldRejectDuplicateEmailIgnoringCase() {

        userRepository.saveAndFlush(
                createUser("user@example.com"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(
                createUser("USER@example.com"))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldReturnEmptyForUnknownEmail() {

        assertThat(
                userRepository.findByEmailIgnoreCase(
                        "unknown@example.com"))
                .isEmpty();
    }

    @Test
    void shouldAssociateUserWithCustomer() {

        Customer customer = createCustomer();

        User user = createUser("customer@example.com");
        user.setCustomer(customer);

        userRepository.saveAndFlush(user);
        entityManager.clear();

        User retrieved = userRepository
                .findByCustomer_Id(customer.getId())
                .orElseThrow();

        assertThat(retrieved.getCustomer().getId())
                .isEqualTo(customer.getId());

        assertThat(
                userRepository.existsByCustomer_Id(
                        customer.getId()))
                .isTrue();
    }

    @Test
    void shouldRejectMultipleUsersForSameCustomer() {

        Customer customer = createCustomer();

        User first = createUser("first@example.com");
        first.setCustomer(customer);

        userRepository.saveAndFlush(first);

        User second = createUser("second@example.com");
        second.setCustomer(customer);

        assertThatThrownBy(() -> userRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldAssignRoleToUser() {

        Role role = roleRepository
                .findByName(RoleName.CUSTOMER)
                .orElseThrow();

        User user = createUser("customer@example.com");
        user.addRole(role);

        userRepository.saveAndFlush(user);
        entityManager.clear();

        User retrieved = userRepository
                .findByIdWithRoles(user.getId())
                .orElseThrow();

        assertThat(retrieved.hasRole(RoleName.CUSTOMER))
                .isTrue();

        assertThat(retrieved.hasRole(RoleName.ADMIN))
                .isFalse();
    }

    @Test
    void shouldSupportMultipleRoles() {

        User user = createUser("staff@example.com");

        user.addRole(
                roleRepository.findByName(RoleName.BANKER)
                        .orElseThrow());

        user.addRole(
                roleRepository.findByName(RoleName.ADMIN)
                        .orElseThrow());

        userRepository.saveAndFlush(user);
        entityManager.clear();

        User retrieved = userRepository
                .findByIdWithRoles(user.getId())
                .orElseThrow();

        assertThat(retrieved.getRoles()).hasSize(2);
        assertThat(retrieved.hasRole(RoleName.BANKER)).isTrue();
        assertThat(retrieved.hasRole(RoleName.ADMIN)).isTrue();
    }

    @Test
    void shouldUpdateUserStatusAndVersion() {

        User user = userRepository.saveAndFlush(
                createUser("user@example.com"));

        Long originalVersion = user.getVersion();

        user.setEnabled(false);
        user.setAccountNonLocked(false);

        userRepository.saveAndFlush(user);
        entityManager.clear();

        User updated = userRepository
                .findById(user.getId())
                .orElseThrow();

        assertThat(updated.isEnabled()).isFalse();
        assertThat(updated.isAccountNonLocked()).isFalse();

        assertThat(updated.getVersion())
                .isEqualTo(originalVersion + 1);
    }

    @Test
    void shouldRetrieveUserWithWriteLock() {

        User user = userRepository.saveAndFlush(
                createUser("user@example.com"));

        entityManager.clear();

        assertThat(
                userRepository.findByIdForUpdate(user.getId())).isPresent();
    }
}