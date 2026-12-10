package com.finova.banking.security.service;

import com.finova.banking.common.exception.BusinessRuleException;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class PasswordService {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_BYTES = 72;

    private final PasswordEncoder passwordEncoder;

    public String hashPassword(String rawPassword) {

        validatePassword(rawPassword);

        return passwordEncoder.encode(rawPassword);
    }

    public boolean matches(
            String rawPassword,
            String encodedPassword) {

        if (rawPassword == null
                || encodedPassword == null
                || rawPassword.isBlank()
                || encodedPassword.isBlank()) {
            return false;
        }

        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            return false;
        }

        return passwordEncoder.matches(
                rawPassword,
                encodedPassword);
    }

    public void validatePassword(String password) {

        if (password == null || password.isBlank()) {
            throw new BusinessRuleException(
                    "Password is required");
        }

        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new BusinessRuleException(
                    "Password must contain at least 12 characters");
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {

            throw new BusinessRuleException(
                    "Password must not exceed 72 UTF-8 bytes");
        }
    }

    public void validateNewPassword(
            String newPassword,
            String currentPasswordHash) {

        validatePassword(newPassword);

        if (matches(newPassword, currentPasswordHash)) {

            throw new BusinessRuleException(
                    "New password must differ from current password");
        }
    }
}