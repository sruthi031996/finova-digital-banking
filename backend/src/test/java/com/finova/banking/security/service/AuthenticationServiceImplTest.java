package com.finova.banking.security.service;

import com.finova.banking.common.exception.DuplicateResourceException;
import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.ResourceNotFoundException;

import com.finova.banking.customer.dto.CustomerResponse;
import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;
import com.finova.banking.customer.repository.CustomerRepository;
import com.finova.banking.customer.service.CustomerService;

import com.finova.banking.security.dto.RegisterRequest;
import com.finova.banking.security.dto.LoginRequest;
import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.exception.InvalidCredentialsException;
import com.finova.banking.security.jwt.JwtService;
import com.finova.banking.security.mapper.UserMapper;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import com.finova.banking.security.repository.RoleRepository;
import com.finova.banking.security.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CustomerService customerService;

    @Mock
    private PasswordService passwordService;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokenService;

    private AuthenticationServiceImpl service;

    private Customer customer;

    private User user;

    private Role customerRole;

    private RegisterRequest registerRequest;

    private LoginRequest loginRequest;

    private static final String EMAIL = "emma@example.com";

    private static final String PASSWORD = "TestPassword123!";

    @BeforeEach
    void setUp() {

        service = new AuthenticationServiceImpl(
                userRepository,
                roleRepository,
                customerRepository,
                customerService,
                passwordService,
                authenticationManager,
                jwtService,
                new UserMapper(),
                refreshTokenService);

        customer = new Customer();

        customer.setId(UUID.randomUUID());
        customer.setEmail(EMAIL);
        customer.setFirstName("Emma");
        customer.setLastName("Wilson");

        customerRole = new Role();

        customerRole.setId(UUID.randomUUID());
        customerRole.setName(RoleName.CUSTOMER);

        user = new User();

        user.setId(UUID.randomUUID());
        user.setCustomer(customer);
        user.setEmail(EMAIL);
        user.setPasswordHash("test-password-hash");
        user.setCreatedAt(Instant.now());
        user.addRole(customerRole);

        registerRequest = new RegisterRequest(
                "Emma",
                "Wilson",
                EMAIL,
                "+14695550123",
                LocalDate.of(1990, 5, 15),
                PASSWORD);

        loginRequest = new LoginRequest(
                EMAIL,
                PASSWORD);
    }

    private void mockTokenGeneration() {

        when(jwtService.generateAccessToken(any()))
                .thenReturn("test-access-token");

        when(jwtService.getAccessTokenExpiration())
                .thenReturn(900L);

        when(refreshTokenService.issueToken(any(UUID.class)))
                .thenAnswer(invocation -> new IssuedRefreshToken(
                        invocation.getArgument(0),
                        "test-refresh-token"));
    }

    private void mockSuccessfulRegistration() {

        when(roleRepository.findByName(RoleName.CUSTOMER))
                .thenReturn(Optional.of(customerRole));

        when(passwordService.hashPassword(PASSWORD))
                .thenReturn("test-password-hash");

        CustomerResponse customerResponse = new CustomerResponse(
                customer.getId(),
                "Emma",
                "Wilson",
                EMAIL,
                "+14695550123",
                LocalDate.of(1990, 5, 15),
                CustomerStatus.ACTIVE,
                Instant.now(),
                Instant.now(),
                0L);

        when(customerService.createCustomer(any()))
                .thenReturn(customerResponse);

        when(customerRepository.findById(customer.getId()))
                .thenReturn(Optional.of(customer));

        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> {

                    User saved = invocation.getArgument(0);

                    saved.setId(UUID.randomUUID());
                    saved.setCreatedAt(Instant.now());

                    return saved;
                });

        mockTokenGeneration();
    }

    private void mockSuccessfulAuthentication() {

        FinovaUserPrincipal principal = new FinovaUserPrincipal(user);

        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities());

        when(userRepository.findUserIdByEmail(EMAIL))
                .thenReturn(Optional.of(user.getId()));
        when(userRepository.findByIdForUpdate(user.getId()))
                .thenReturn(Optional.of(user));
        when(authenticationManager.authenticate(any()))
                .thenReturn(authentication);

        when(userRepository.findByIdWithRoles(user.getId()))
                .thenReturn(Optional.of(user));
    }

    @Test
    void shouldRegisterCustomerSuccessfully() {

        mockSuccessfulRegistration();

        var response = service.register(registerRequest);

        assertThat(response.accessToken())
                .isEqualTo("test-access-token");

        assertThat(response.tokenType())
                .isEqualTo("Bearer");

        assertThat(response.expiresIn())
                .isEqualTo(900L);

        assertThat(response.user().email())
                .isEqualTo(EMAIL);

        assertThat(response.user().customerId())
                .isEqualTo(customer.getId());

        assertThat(response.user().roles())
                .containsExactly(RoleName.CUSTOMER);
    }

    @Test
    void shouldPersistHashedPassword() {

        mockSuccessfulRegistration();

        service.register(registerRequest);

        verify(userRepository).saveAndFlush(
                argThat(saved -> saved.getPasswordHash()
                        .equals("test-password-hash")
                        && !saved.getPasswordHash()
                                .equals(PASSWORD)));
    }

    @Test
    void shouldAssignOnlyCustomerRole() {

        mockSuccessfulRegistration();

        service.register(registerRequest);

        verify(userRepository).saveAndFlush(
                argThat(saved -> saved.getRoles().size() == 1
                        && saved.hasRole(RoleName.CUSTOMER)
                        && !saved.hasRole(RoleName.ADMIN)
                        && !saved.hasRole(RoleName.BANKER)));
    }

    @Test
    void shouldNormalizeRegistrationEmail() {

        mockSuccessfulRegistration();

        var request = new RegisterRequest(
                "Emma",
                "Wilson",
                "  EMMA@EXAMPLE.COM  ",
                "+14695550123",
                LocalDate.of(1990, 5, 15),
                PASSWORD);

        var response = service.register(request);

        assertThat(response.user().email())
                .isEqualTo(EMAIL);

        verify(userRepository)
                .existsByEmailIgnoreCase(EMAIL);
    }

    @Test
    void shouldRejectExistingUserEmail() {

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(true);

        assertThatThrownBy(() -> service.register(registerRequest)).isInstanceOf(DuplicateResourceException.class);

        verifyNoInteractions(customerService, jwtService);
    }

    @Test
    void shouldRejectExistingCustomerEmail() {

        when(customerRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(true);

        assertThatThrownBy(() -> service.register(registerRequest)).isInstanceOf(DuplicateResourceException.class);

        verifyNoInteractions(customerService, jwtService);
    }

    @Test
    void shouldRejectInvalidPassword() {

        doThrow(new BusinessRuleException("Invalid password"))
                .when(passwordService)
                .validatePassword(PASSWORD);

        assertThatThrownBy(() -> service.register(registerRequest)).isInstanceOf(BusinessRuleException.class);

        verifyNoInteractions(
                userRepository,
                customerService);
    }

    @Test
    void shouldRejectMissingCustomerRole() {

        when(roleRepository.findByName(RoleName.CUSTOMER))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(registerRequest)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(customerService, jwtService);
    }

    @Test
    void shouldLoginSuccessfully() {

        mockSuccessfulAuthentication();

        mockTokenGeneration();

        var response = service.login(loginRequest);

        assertThat(response.accessToken())
                .isEqualTo("test-access-token");

        assertThat(response.user().id())
                .isEqualTo(user.getId());

        assertThat(response.user().roles())
                .containsExactly(RoleName.CUSTOMER);
        assertThat(response.refreshToken())
                .isEqualTo("test-refresh-token");
    }

    @Test
    void shouldRejectIncorrectCredentials() {

        when(authenticationManager.authenticate(any()))
                .thenThrow(
                        new BadCredentialsException("Invalid"));

        assertThatThrownBy(() -> service.login(loginRequest))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectDisabledUser() {

        when(authenticationManager.authenticate(any()))
                .thenThrow(
                        new DisabledException("Disabled"));

        assertThatThrownBy(() -> service.login(loginRequest)).isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectLockedUser() {

        when(authenticationManager.authenticate(any()))
                .thenThrow(
                        new LockedException("Locked"));

        assertThatThrownBy(() -> service.login(loginRequest)).isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectOversizedLoginPassword() {

        var request = new LoginRequest(
                EMAIL,
                "é".repeat(37));

        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(
                authenticationManager,
                jwtService);
    }

    @Test
    void shouldRejectBlankLoginPassword() {

        var request = new LoginRequest(EMAIL, " ");

        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(authenticationManager);
    }

    @Test
    void shouldRejectUserDisabledAfterAuthentication() {

        user.setEnabled(false);

        mockSuccessfulAuthentication();

        assertThatThrownBy(() -> service.login(loginRequest)).isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRetrieveCurrentUser() {

        when(userRepository.findByIdWithRoles(user.getId()))
                .thenReturn(Optional.of(user));

        var response = service.getCurrentUser(user.getId());

        assertThat(response.id())
                .isEqualTo(user.getId());

        assertThat(response.email())
                .isEqualTo(EMAIL);

        assertThat(response.roles())
                .containsExactly(RoleName.CUSTOMER);
    }

    @Test
    void shouldRejectUnknownCurrentUser() {

        UUID unknownId = UUID.randomUUID();

        when(userRepository.findByIdWithRoles(unknownId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCurrentUser(unknownId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldRemoveCredentialsBeforeTokenGeneration() {

        mockSuccessfulAuthentication();

        mockTokenGeneration();

        service.login(loginRequest);

        verify(jwtService).generateAccessToken(
                argThat(principal -> principal.getPassword() == null));
    }
    @Test
    void shouldLockUserBeforeVerifyingCredentialsAndIssuingTokens() {
        mockSuccessfulAuthentication();
        mockTokenGeneration();
        service.login(loginRequest);
        var order = inOrder(userRepository, authenticationManager, refreshTokenService);
        order.verify(userRepository).findUserIdByEmail(EMAIL);
        order.verify(userRepository).findByIdForUpdate(user.getId());
        order.verify(authenticationManager).authenticate(any());
        order.verify(refreshTokenService).issueToken(user.getId());
    }

    @Test
    void shouldRejectSuccessfulAuthenticationWithoutLockedUser() {
        var principal = new FinovaUserPrincipal(user);
        when(authenticationManager.authenticate(any())).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal, null, principal.getAuthorities()));
        assertThatThrownBy(() -> service.login(loginRequest))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(refreshTokenService, jwtService);
    }
}
