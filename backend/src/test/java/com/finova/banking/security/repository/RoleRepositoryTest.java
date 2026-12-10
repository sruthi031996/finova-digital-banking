package com.finova.banking.security.repository;

import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RoleRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private RoleRepository roleRepository;

    @Test
    void shouldContainThreeDefaultRoles() {

        assertThat(roleRepository.findAll())
                .extracting(Role::getName)
                .containsExactlyInAnyOrder(
                        RoleName.CUSTOMER,
                        RoleName.BANKER,
                        RoleName.ADMIN);
    }

    @ParameterizedTest
    @EnumSource(RoleName.class)
    void shouldFindDefaultRole(RoleName roleName) {

        Role role = roleRepository
                .findByName(roleName)
                .orElseThrow();

        assertThat(role.getId()).isNotNull();
        assertThat(role.getName()).isEqualTo(roleName);
        assertThat(role.getDescription()).isNotBlank();
        assertThat(role.getCreatedAt()).isNotNull();
    }

    @ParameterizedTest
    @EnumSource(RoleName.class)
    void shouldDetectExistingRole(RoleName roleName) {

        assertThat(
                roleRepository.existsByName(roleName)).isTrue();
    }

    @Test
    void shouldRejectDuplicateRole() {

        Role role = new Role();

        role.setName(RoleName.ADMIN);
        role.setDescription("Duplicate admin");

        assertThatThrownBy(() -> roleRepository.saveAndFlush(role)).isInstanceOf(DataIntegrityViolationException.class);
    }
}