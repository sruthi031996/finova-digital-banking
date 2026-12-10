package com.finova.banking.security.filter;

import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.jwt.JwtService;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import com.finova.banking.security.service.CustomUserDetailsService;

import jakarta.servlet.FilterChain;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.BadJwtException;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private FilterChain filterChain;

    private JwtAuthenticationFilter filter;

    private MockHttpServletRequest request;

    private MockHttpServletResponse response;

    private User user;

    private static final String TOKEN = "test-access-token";

    @BeforeEach
    void setUp() {

        SecurityContextHolder.clearContext();

        filter = new JwtAuthenticationFilter(
                jwtService,
                userDetailsService);

        request = new MockHttpServletRequest();

        response = new MockHttpServletResponse();

        user = new User();

        user.setId(UUID.randomUUID());
        user.setEmail("emma@example.com");
        user.setPasswordHash("test-password-hash");
        user.setEnabled(true);
        user.setAccountNonLocked(true);

        Role role = new Role();

        role.setName(RoleName.CUSTOMER);

        user.addRole(role);
    }

    @AfterEach
    void tearDown() {

        SecurityContextHolder.clearContext();
    }

    private void addBearerToken() {

        request.addHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + TOKEN);
    }

    private void mockValidUser() {

        when(jwtService.extractUserId(TOKEN))
                .thenReturn(user.getId());

        when(userDetailsService.loadUserById(user.getId()))
                .thenReturn(new FinovaUserPrincipal(user));
    }

    @Test
    void shouldAuthenticateValidToken() throws Exception {

        addBearerToken();

        mockValidUser();

        filter.doFilter(request, response, filterChain);

        var authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        assertThat(authentication).isNotNull();

        assertThat(authentication.isAuthenticated())
                .isTrue();

        var principal = (FinovaUserPrincipal) authentication.getPrincipal();

        assertThat(principal.getUserId())
                .isEqualTo(user.getId());

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldMapCurrentUserAuthorities() throws Exception {

        addBearerToken();

        Role banker = new Role();

        banker.setName(RoleName.BANKER);

        user.addRole(banker);

        mockValidUser();

        filter.doFilter(request, response, filterChain);

        var authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder(
                        "ROLE_CUSTOMER",
                        "ROLE_BANKER");
    }

    @Test
    void shouldEraseCredentials() throws Exception {

        addBearerToken();

        mockValidUser();

        filter.doFilter(request, response, filterChain);

        var authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        var principal = (FinovaUserPrincipal) authentication.getPrincipal();

        assertThat(authentication.getCredentials())
                .isNull();

        assertThat(principal.getPassword()).isNull();

        assertThat(principal.getPasswordHash()).isNull();
    }

    @Test
    void shouldContinueWithoutAuthorizationHeader()
            throws Exception {

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNull();

        verifyNoInteractions(
                jwtService,
                userDetailsService);

        verify(filterChain).doFilter(request, response);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Basic dGVzdA==",
            "Bearer",
            "Bearer ",
            "Bearer    "
    })
    void shouldIgnoreInvalidAuthorizationHeader(
            String header) throws Exception {

        request.addHeader(
                HttpHeaders.AUTHORIZATION,
                header);

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNull();

        verifyNoInteractions(
                jwtService,
                userDetailsService);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldSupportCaseInsensitiveBearerScheme()
            throws Exception {

        request.addHeader(
                HttpHeaders.AUTHORIZATION,
                "bearer " + TOKEN);

        mockValidUser();

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNotNull();
    }

    @Test
    void shouldRejectInvalidJwt() throws Exception {

        addBearerToken();

        when(jwtService.extractUserId(TOKEN))
                .thenThrow(new BadJwtException("Invalid token"));

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNull();

        verifyNoInteractions(userDetailsService);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldRejectUnknownUser() throws Exception {

        addBearerToken();

        when(jwtService.extractUserId(TOKEN))
                .thenReturn(user.getId());

        when(userDetailsService.loadUserById(user.getId()))
                .thenThrow(
                        new UsernameNotFoundException(
                                "User not found"));

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNull();

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldRejectDisabledUser() throws Exception {

        addBearerToken();

        user.setEnabled(false);

        mockValidUser();

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNull();

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldRejectLockedUser() throws Exception {

        addBearerToken();

        user.setAccountNonLocked(false);

        mockValidUser();

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNull();

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldPreserveExistingAuthentication()
            throws Exception {

        addBearerToken();

        var existingAuthentication = UsernamePasswordAuthenticationToken.authenticated(
                "existing-user",
                null,
                List.of());

        SecurityContextHolder.getContext()
                .setAuthentication(existingAuthentication);

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication())
                .isSameAs(existingAuthentication);

        verifyNoInteractions(
                jwtService,
                userDetailsService);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldSetAuthenticationDetails() throws Exception {

        addBearerToken();

        mockValidUser();

        filter.doFilter(request, response, filterChain);

        var authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        assertThat(authentication.getDetails()).isNotNull();
    }

    @Test
    void shouldRejectInvalidTokenArgument() throws Exception {

        addBearerToken();

        when(jwtService.extractUserId(TOKEN))
                .thenThrow(
                        new IllegalArgumentException(
                                "Invalid token argument"));

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext()
                .getAuthentication()).isNull();

        verifyNoInteractions(userDetailsService);

        verify(filterChain).doFilter(request, response);
    }
}