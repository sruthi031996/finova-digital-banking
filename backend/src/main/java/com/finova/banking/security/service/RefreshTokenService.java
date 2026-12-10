package com.finova.banking.security.service;

import com.finova.banking.security.entity.RefreshToken;
import com.finova.banking.security.entity.User;
import com.finova.banking.security.exception.InvalidRefreshTokenException;
import com.finova.banking.security.repository.RefreshTokenRepository;
import com.finova.banking.security.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    private final UserRepository userRepository;

    private final RefreshTokenGenerator tokenGenerator;

    private final long expirationSeconds;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            RefreshTokenGenerator tokenGenerator,
            @Value("${finova.security.refresh-token.expiration}") long expirationSeconds) {

        if (expirationSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Refresh token expiration must be positive");
        }

        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.tokenGenerator = tokenGenerator;
        this.expirationSeconds = expirationSeconds;
    }

    @Transactional
    public IssuedRefreshToken issueToken(UUID userId) {

        User user = lockUser(userId);

        validateUser(user);

        return createToken(
                user,
                UUID.randomUUID());
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public IssuedRefreshToken rotateToken(String rawToken) {

        String tokenHash = validateAndHash(rawToken);

        UUID userId = refreshTokenRepository
                .findUserIdByTokenHash(tokenHash)
                .orElseThrow(this::invalidToken);

        User user = lockUser(userId);

        RefreshToken existingToken = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(this::invalidToken);

        if (existingToken.isRevoked()) {

            refreshTokenRepository.revokeTokenFamily(
                    existingToken.getFamilyId(),
                    Instant.now());

            log.warn(
                    "Refresh token reuse detected for user ID: {}",
                    userId);

            throw invalidToken();
        }

        if (existingToken.isExpired()) {
            throw invalidToken();
        }

        validateUser(user);

        String replacementRawToken = tokenGenerator.generateToken();

        RefreshToken replacement = buildToken(
                user,
                existingToken.getFamilyId(),
                replacementRawToken);

        refreshTokenRepository.saveAndFlush(replacement);

        existingToken.revoke();

        existingToken.setReplacedByToken(replacement);

        refreshTokenRepository.saveAndFlush(existingToken);

        return new IssuedRefreshToken(
                userId,
                replacementRawToken);
    }

    @Transactional
    public void revokeToken(
            UUID authenticatedUserId,
            String rawToken) {

        String tokenHash = validateAndHash(rawToken);

        UUID tokenOwnerId = refreshTokenRepository
                .findUserIdByTokenHash(tokenHash)
                .orElseThrow(this::invalidToken);

        if (!tokenOwnerId.equals(authenticatedUserId)) {
            throw invalidToken();
        }

        lockUser(authenticatedUserId);

        RefreshToken token = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(this::invalidToken);

        refreshTokenRepository.revokeTokenFamily(
                token.getFamilyId(),
                Instant.now());
    }

    @Transactional
    public void revokeAllUserTokens(UUID userId) {

        lockUser(userId);

        refreshTokenRepository.revokeAllUserTokens(
                userId,
                Instant.now());
    }

    private IssuedRefreshToken createToken(
            User user,
            UUID familyId) {

        String rawToken = tokenGenerator.generateToken();

        RefreshToken token = buildToken(
                user,
                familyId,
                rawToken);

        refreshTokenRepository.saveAndFlush(token);

        return new IssuedRefreshToken(
                user.getId(),
                rawToken);
    }

    private RefreshToken buildToken(
            User user,
            UUID familyId,
            String rawToken) {

        Instant now = Instant.now();

        RefreshToken token = new RefreshToken();

        token.setUser(user);
        token.setFamilyId(familyId);

        token.setTokenHash(
                tokenGenerator.hashToken(rawToken));

        token.setCreatedAt(now);

        token.setExpiresAt(
                now.plusSeconds(expirationSeconds));

        return token;
    }

    private User lockUser(UUID userId) {

        return userRepository
                .findByIdForUpdate(userId)
                .orElseThrow(this::invalidToken);
    }

    private void validateUser(User user) {

        if (!user.isEnabled()
                || !user.isAccountNonLocked()) {

            throw invalidToken();
        }
    }

    private String validateAndHash(String rawToken) {

        if (rawToken == null
                || !rawToken.matches("[A-Za-z0-9_-]{43}")) {

            throw invalidToken();
        }

        return tokenGenerator.hashToken(rawToken);
    }

    private InvalidRefreshTokenException invalidToken() {

        return new InvalidRefreshTokenException(
                "Invalid or expired refresh token");
    }
}