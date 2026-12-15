package com.finova.banking.security.service;

import com.finova.banking.common.exception.DuplicateResourceException;
import com.finova.banking.common.exception.ResourceNotFoundException;

import com.finova.banking.customer.dto.CreateCustomerRequest;
import com.finova.banking.customer.dto.CustomerResponse;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.repository.CustomerRepository;
import com.finova.banking.customer.service.CustomerService;

import com.finova.banking.security.dto.AuthenticationResponse;
import com.finova.banking.security.dto.RegisterRequest;
import com.finova.banking.security.dto.LoginRequest;
import com.finova.banking.security.dto.UserResponse;

import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.entity.User;

import com.finova.banking.security.exception.InvalidCredentialsException;
import com.finova.banking.security.jwt.JwtService;
import com.finova.banking.security.mapper.UserMapper;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import com.finova.banking.security.repository.RoleRepository;
import com.finova.banking.security.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import com.finova.banking.security.dto.RefreshTokenRequest;
import com.finova.banking.security.dto.LogoutRequest;
import com.finova.banking.security.dto.ChangePasswordRequest;

import com.finova.banking.security.exception.InvalidRefreshTokenException;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthenticationServiceImpl
                implements AuthenticationService {

        private final UserRepository userRepository;

        private final RoleRepository roleRepository;

        private final CustomerRepository customerRepository;

        private final CustomerService customerService;

        private final PasswordService passwordService;

        private final AuthenticationManager authenticationManager;

        private final JwtService jwtService;

        private final UserMapper userMapper;
        private final RefreshTokenService refreshTokenService;

        @Override
        @Transactional
        public AuthenticationResponse register(
                        RegisterRequest request) {

                String email = normalizeEmail(request.email());

                passwordService.validatePassword(
                                request.password());

                if (userRepository.existsByEmailIgnoreCase(email)
                                || customerRepository.existsByEmailIgnoreCase(email)) {

                        throw new DuplicateResourceException(
                                        "Unable to register with the provided email");
                }

                Role customerRole = roleRepository
                                .findByName(RoleName.CUSTOMER)
                                .orElseThrow(() -> new IllegalStateException(
                                                "Customer role is not configured"));

                String passwordHash = passwordService.hashPassword(
                                request.password());

                CreateCustomerRequest customerRequest = new CreateCustomerRequest(
                                request.firstName(),
                                request.lastName(),
                                email,
                                request.phoneNumber(),
                                request.dateOfBirth());

                CustomerResponse customerResponse = customerService.createCustomer(
                                customerRequest);

                Customer customer = customerRepository
                                .findById(customerResponse.id())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Customer not found"));

                User user = new User();

                user.setCustomer(customer);
                user.setEmail(email);
                user.setPasswordHash(passwordHash);
                user.setEnabled(true);
                user.setAccountNonLocked(true);

                user.addRole(customerRole);

                User savedUser = userRepository.saveAndFlush(user);

                log.info(
                                "Customer registration completed for user ID: {}",
                                savedUser.getId());

                return buildAuthenticationResponse(savedUser);
        }

        @Override
        @Transactional
        public AuthenticationResponse login(
                        LoginRequest request) {

                String email = normalizeEmail(request.email());

                if (request.password() == null
                                || request.password().isBlank()
                                || request.password()
                                                .getBytes(StandardCharsets.UTF_8).length > 72) {

                        throw invalidCredentials();
                }

                // Acquire the same user-row lock used by password changes before
                // loading credentials into the persistence context.
                UUID lockedUserId = userRepository.findUserIdByEmail(email)
                                .flatMap(userRepository::findByIdForUpdate)
                                .map(User::getId)
                                .orElse(null);

                Authentication authentication;

                try {

                        authentication = authenticationManager.authenticate(
                                        UsernamePasswordAuthenticationToken
                                                        .unauthenticated(
                                                                        email,
                                                                        request.password()));

                } catch (AuthenticationException ex) {

                        throw invalidCredentials();
                }

                FinovaUserPrincipal principal = (FinovaUserPrincipal) authentication.getPrincipal();

                if (lockedUserId == null || !lockedUserId.equals(principal.getUserId())) {
                        throw invalidCredentials();
                }

                User user = userRepository
                                .findByIdWithRoles(principal.getUserId())
                                .orElseThrow(this::invalidCredentials);

                if (!user.isEnabled()
                                || !user.isAccountNonLocked()) {

                        throw invalidCredentials();
                }

                log.info(
                                "Authentication successful for user ID: {}",
                                user.getId());

                return buildAuthenticationResponse(user);
        }

        @Override
        public UserResponse getCurrentUser(UUID userId) {

                User user = userRepository
                                .findByIdWithRoles(userId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "User not found"));

                return userMapper.toResponse(user);
        }

        private AuthenticationResponse buildAuthenticationResponse(
                        User user) {

                IssuedRefreshToken refreshToken = refreshTokenService.issueToken(user.getId());

                return buildAuthenticationResponse(
                                user,
                                refreshToken.rawToken());
        }

        private AuthenticationResponse buildAuthenticationResponse(
                        User user,
                        String rawRefreshToken) {

                FinovaUserPrincipal principal = new FinovaUserPrincipal(user);

                principal.eraseCredentials();

                String accessToken = jwtService.generateAccessToken(principal);

                return new AuthenticationResponse(
                                accessToken,
                                rawRefreshToken,
                                "Bearer",
                                jwtService.getAccessTokenExpiration(),
                                userMapper.toResponse(user));
        }

        private String normalizeEmail(String email) {

                if (email == null || email.isBlank()) {

                        throw invalidCredentials();
                }

                return email.strip()
                                .toLowerCase(Locale.ROOT);
        }

        private InvalidCredentialsException invalidCredentials() {

                return new InvalidCredentialsException(
                                "Invalid email or password");
        }

        @Override
        @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
        public AuthenticationResponse refresh(
                        RefreshTokenRequest request) {

                IssuedRefreshToken rotatedToken = refreshTokenService.rotateToken(
                                request.refreshToken());

                User user = userRepository
                                .findByIdWithRoles(rotatedToken.userId())
                                .orElseThrow(() -> new InvalidRefreshTokenException(
                                                "Invalid or expired refresh token"));

                return buildAuthenticationResponse(
                                user,
                                rotatedToken.rawToken());
        }

        @Override
        @Transactional
        public void logout(
                        UUID userId,
                        LogoutRequest request) {

                refreshTokenService.revokeToken(
                                userId,
                                request.refreshToken());
        }

        @Override
        @Transactional
        public void changePassword(
                        UUID userId,
                        ChangePasswordRequest request) {

                User user = userRepository
                                .findByIdForUpdate(userId)
                                .orElseThrow(this::invalidCredentials);

                if (!user.isEnabled()
                                || !user.isAccountNonLocked()) {

                        throw invalidCredentials();
                }

                if (!passwordService.matches(
                                request.currentPassword(),
                                user.getPasswordHash())) {

                        throw new InvalidCredentialsException(
                                        "Current password is incorrect.");
                }

                passwordService.validateNewPassword(
                                request.newPassword(),
                                user.getPasswordHash());

                user.setPasswordHash(
                                passwordService.hashPassword(
                                                request.newPassword()));

                userRepository.saveAndFlush(user);

                refreshTokenService.revokeAllUserTokens(userId);

                log.info(
                                "Password changed for user ID: {}",
                                userId);
        }
}
