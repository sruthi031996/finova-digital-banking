package com.finova.banking.security.service;

import com.finova.banking.security.entity.User;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import com.finova.banking.security.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomUserDetailsService
        implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public FinovaUserPrincipal loadUserByUsername(
            String username) {

        if (username == null || username.isBlank()) {

            throw new UsernameNotFoundException(
                    "User not found");
        }

        String normalizedEmail = username
                .strip()
                .toLowerCase(Locale.ROOT);

        User user = userRepository
                .findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found"));

        return new FinovaUserPrincipal(user);
    }

    public FinovaUserPrincipal loadUserById(UUID userId) {

        if (userId == null) {

            throw new UsernameNotFoundException(
                    "User not found");
        }

        User user = userRepository
                .findByIdWithRoles(userId)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found"));

        return new FinovaUserPrincipal(user);
    }
}