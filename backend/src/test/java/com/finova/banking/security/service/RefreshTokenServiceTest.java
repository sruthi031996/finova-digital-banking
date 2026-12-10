package com.finova.banking.security.service;

import com.finova.banking.security.entity.RefreshToken;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.exception.InvalidRefreshTokenException;
import com.finova.banking.security.repository.RefreshTokenRepository;
import com.finova.banking.security.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository tokenRepository;

    @Mock
    private UserRepository userRepository;

    private RefreshTokenGenerator generator;

    private RefreshTokenService service;

    private User user;

    private RefreshToken existingToken;

    private String rawToken;

    @BeforeEach
    void setUp() {

        generator = new RefreshTokenGenerator();

        service = new RefreshTokenService(
                tokenRepository,
                userRepository,
                generator,
                604800);

        user = new User();

        user.setId(UUID.randomUUID());
        user.setEmail("emma@example.com");
        user.setEnabled(true);
        user.setAccountNonLocked(true);

        rawToken = generator.generateToken();

        existingToken = new RefreshToken();

        existingToken.setId(UUID.randomUUID());
        existingToken.setUser(user);
        existingToken.setFamilyId(UUID.randomUUID());

        existingToken.setTokenHash(
                generator.hashToken(rawToken));

        existingToken.setCreatedAt(Instant.now());

        existingToken.setExpiresAt(
                Instant.now().plusSeconds(604800));
    }

    private void mockUserLock() {

        when(userRepository.findByIdForUpdate(user.getId()))
                .thenReturn(Optional.of(user));
    }

    private void mockExistingToken() {

        when(tokenRepository.findUserIdByTokenHash(
                existingToken.getTokenHash())).thenReturn(Optional.of(user.getId()));

        mockUserLock();

        when(tokenRepository.findByTokenHashForUpdate(
                existingToken.getTokenHash())).thenReturn(Optional.of(existingToken));
    }

    @Test
    void shouldIssueRefreshToken() {

        mockUserLock();

        var result = service.issueToken(user.getId());

        assertThat(result.userId())
                .isEqualTo(user.getId());

        assertThat(result.rawToken()).hasSize(43);

        verify(tokenRepository).saveAndFlush(
                argThat(token -> token.getTokenHash().equals(
                        generator.hashToken(
                                result.rawToken()))
                        && !token.getTokenHash().equals(
                                result.rawToken())));
    }

    @Test
    void shouldRejectUnknownUser() {

        when(userRepository.findByIdForUpdate(user.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.issueToken(user.getId())).isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(tokenRepository);
    }

    @Test
    void shouldRejectDisabledUser() {

        user.setEnabled(false);

        mockUserLock();

        assertThatThrownBy(() -> service.issueToken(user.getId())).isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(tokenRepository);
    }

    @Test
    void shouldRotateRefreshToken() {

        mockExistingToken();

        var result = service.rotateToken(rawToken);

        assertThat(result.rawToken())
                .isNotEqualTo(rawToken);

        assertThat(existingToken.isRevoked())
                .isTrue();

        assertThat(existingToken.getReplacedByToken())
                .isNotNull();

        assertThat(
                existingToken.getReplacedByToken()
                        .getFamilyId())
                .isEqualTo(existingToken.getFamilyId());

        verify(tokenRepository, times(2))
                .saveAndFlush(any(RefreshToken.class));
    }

    @Test
    void shouldDetectTokenReuse() {

        existingToken.revoke();

        mockExistingToken();

        assertThatThrownBy(() -> service.rotateToken(rawToken)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(tokenRepository).revokeTokenFamily(
                eq(existingToken.getFamilyId()),
                any(Instant.class));

        verify(tokenRepository, never())
                .saveAndFlush(any(RefreshToken.class));
    }

    @Test
    void shouldRejectExpiredToken() {

        existingToken.setExpiresAt(
                Instant.now().minusSeconds(60));

        mockExistingToken();

        assertThatThrownBy(() -> service.rotateToken(rawToken)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(tokenRepository, never())
                .saveAndFlush(any(RefreshToken.class));
    }

    @Test
    void shouldRejectUnknownToken() {

        when(tokenRepository.findUserIdByTokenHash(
                generator.hashToken(rawToken))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rotateToken(rawToken)).isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldRejectMalformedToken() {

        assertThatThrownBy(() -> service.rotateToken("invalid-token")).isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(
                tokenRepository,
                userRepository);
    }

    @Test
    void shouldRejectNullToken() {

        assertThatThrownBy(() -> service.rotateToken(null)).isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(
                tokenRepository,
                userRepository);
    }

    @Test
    void shouldRevokeTokenFamilyDuringLogout() {

        mockExistingToken();

        service.revokeToken(user.getId(), rawToken);

        verify(tokenRepository).revokeTokenFamily(
                eq(existingToken.getFamilyId()),
                any(Instant.class));
    }

    @Test
    void shouldRejectLogoutForAnotherUsersToken() {

        when(tokenRepository.findUserIdByTokenHash(
                existingToken.getTokenHash())).thenReturn(Optional.of(user.getId()));

        assertThatThrownBy(() -> service.revokeToken(
                UUID.randomUUID(),
                rawToken)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(tokenRepository, never())
                .revokeTokenFamily(any(), any());
    }

    @Test
    void shouldRevokeAllUserTokens() {

        mockUserLock();

        service.revokeAllUserTokens(user.getId());

        verify(tokenRepository).revokeAllUserTokens(
                eq(user.getId()),
                any(Instant.class));
    }

    @Test
    void shouldRejectLockedUserDuringRotation() {

        user.setAccountNonLocked(false);

        mockExistingToken();

        assertThatThrownBy(() -> service.rotateToken(rawToken)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(tokenRepository, never())
                .saveAndFlush(any(RefreshToken.class));
    }
}