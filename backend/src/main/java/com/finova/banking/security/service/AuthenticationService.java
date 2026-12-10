package com.finova.banking.security.service;

import com.finova.banking.security.dto.*;

import java.util.UUID;

public interface AuthenticationService {

    AuthenticationResponse register(
            RegisterRequest request);

    AuthenticationResponse login(
            LoginRequest request);

    AuthenticationResponse refresh(
            RefreshTokenRequest request);

    void logout(
            UUID userId,
            LogoutRequest request);

    void changePassword(
            UUID userId,
            ChangePasswordRequest request);

    UserResponse getCurrentUser(UUID userId);
}