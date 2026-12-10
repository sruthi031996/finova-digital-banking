package com.finova.banking.security.principal;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.entity.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.core.GrantedAuthority;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FinovaUserPrincipalTest {

    private User user;

    @BeforeEach
    void setUp() {

        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("emma@example.com");
        user.setPasswordHash("test-password-hash");
        user.setEnabled(true);
        user.setAccountNonLocked(true);

        Customer customer = new Customer();
        customer.setId(UUID.randomUUID());

        user.setCustomer(customer);

        Role role = new Role();
        role.setName(RoleName.CUSTOMER);

        user.addRole(role);
    }

    @Test
    void shouldMapUserIdentity() {

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.getUserId())
                .isEqualTo(user.getId());

        assertThat(principal.getUsername())
                .isEqualTo(user.getEmail());

        assertThat(principal.getPassword())
                .isEqualTo(user.getPasswordHash());
    }

    @Test
    void shouldMapCustomerId() {

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.getCustomerId())
                .isEqualTo(user.getCustomer().getId());
    }

    @Test
    void shouldSupportStaffWithoutCustomer() {

        user.setCustomer(null);

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.getCustomerId()).isNull();
    }

    @Test
    void shouldMapCustomerAuthority() {

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void shouldMapMultipleAuthorities() {

        Role admin = new Role();
        admin.setName(RoleName.ADMIN);

        user.addRole(admin);

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder(
                        "ROLE_CUSTOMER",
                        "ROLE_ADMIN");
    }

    @Test
    void shouldMapDisabledUser() {

        user.setEnabled(false);

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.isEnabled()).isFalse();
    }

    @Test
    void shouldMapLockedUser() {

        user.setAccountNonLocked(false);

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.isAccountNonLocked())
                .isFalse();
    }

    @Test
    void shouldMapDefaultAccountFlags() {

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.isEnabled()).isTrue();
        assertThat(principal.isAccountNonLocked()).isTrue();
        assertThat(principal.isAccountNonExpired()).isTrue();
        assertThat(principal.isCredentialsNonExpired())
                .isTrue();
    }

    @Test
    void shouldSupportUserWithoutAuthorities() {

        user.getRoles().clear();

        var principal = new FinovaUserPrincipal(user);

        assertThat(principal.getAuthorities()).isEmpty();
    }
}