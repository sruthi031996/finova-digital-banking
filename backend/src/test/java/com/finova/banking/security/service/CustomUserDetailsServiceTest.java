package com.finova.banking.security.service;

import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService userDetailsService;

    private User user;

    @BeforeEach
    void setUp() {

        user = new User();

        user.setId(UUID.randomUUID());
        user.setEmail("emma@example.com");
        user.setPasswordHash("test-password-hash");

        Role role = new Role();
        role.setName(RoleName.CUSTOMER);

        user.addRole(role);
    }

    @Test
    void shouldLoadUserByEmail() {

        when(userRepository.findByEmailIgnoreCase(
                "emma@example.com")).thenReturn(Optional.of(user));

        var principal = userDetailsService
                .loadUserByUsername("emma@example.com");

        assertThat(principal.getUserId())
                .isEqualTo(user.getId());

        assertThat(principal.getUsername())
                .isEqualTo("emma@example.com");
    }

    @Test
    void shouldNormalizeEmail() {

        when(userRepository.findByEmailIgnoreCase(
                "emma@example.com")).thenReturn(Optional.of(user));

        userDetailsService.loadUserByUsername(
                "  EMMA@EXAMPLE.COM  ");

        verify(userRepository)
                .findByEmailIgnoreCase("emma@example.com");
    }

    @Test
    void shouldRejectUnknownEmail() {

        when(userRepository.findByEmailIgnoreCase(
                "unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername(
                "unknown@example.com")).isInstanceOf(UsernameNotFoundException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " " })
    void shouldRejectInvalidEmail(String email) {

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername(email))
                .isInstanceOf(UsernameNotFoundException.class);

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldLoadUserById() {

        when(userRepository.findByIdWithRoles(user.getId()))
                .thenReturn(Optional.of(user));

        var principal = userDetailsService
                .loadUserById(user.getId());

        assertThat(principal.getUserId())
                .isEqualTo(user.getId());
    }

    @Test
    void shouldRejectUnknownUserId() {

        UUID id = UUID.randomUUID();

        when(userRepository.findByIdWithRoles(id))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserById(id)).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void shouldRejectNullUserId() {

        assertThatThrownBy(() -> userDetailsService.loadUserById(null)).isInstanceOf(UsernameNotFoundException.class);

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldPreserveDisabledUserStatus() {

        user.setEnabled(false);

        when(userRepository.findByIdWithRoles(user.getId()))
                .thenReturn(Optional.of(user));

        var principal = userDetailsService
                .loadUserById(user.getId());

        assertThat(principal.isEnabled()).isFalse();
    }

    @Test
    void shouldPreserveLockedUserStatus() {

        user.setAccountNonLocked(false);

        when(userRepository.findByIdWithRoles(user.getId()))
                .thenReturn(Optional.of(user));

        var principal = userDetailsService
                .loadUserById(user.getId());

        assertThat(principal.isAccountNonLocked()).isFalse();
    }
}