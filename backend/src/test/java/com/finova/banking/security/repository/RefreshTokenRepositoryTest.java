package com.finova.banking.security.repository;

import com.finova.banking.security.entity.RefreshToken;
import com.finova.banking.security.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RefreshTokenRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private RefreshTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User createUser() {

        User user = new User();

        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setPasswordHash("test-only-password-hash");

        return userRepository.saveAndFlush(user);
    }

    private RefreshToken createToken(
            User user,
            String tokenHash,
            UUID familyId) {

        RefreshToken token = new RefreshToken();

        token.setUser(user);
        token.setTokenHash(tokenHash);
        token.setFamilyId(familyId);
        token.setCreatedAt(Instant.now());
        token.setExpiresAt(
                Instant.now().plus(7, ChronoUnit.DAYS));

        return token;
    }

    @Test
    void shouldSaveRefreshToken() {

        User user = createUser();

        RefreshToken token = tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), UUID.randomUUID()));

        assertThat(token.getId()).isNotNull();
        assertThat(token.isActive()).isTrue();
        assertThat(token.isRevoked()).isFalse();
        assertThat(token.isExpired()).isFalse();
    }

    @Test
    void shouldFindTokenByHash() {

        User user = createUser();

        tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), UUID.randomUUID()));

        assertThat(
                tokenRepository.findByTokenHash("a".repeat(64))).isPresent();
    }

    @Test
    void shouldReturnEmptyForUnknownHash() {

        assertThat(
                tokenRepository.findByTokenHash("b".repeat(64))).isEmpty();
    }

    @Test
    void shouldFindUserIdByTokenHash() {

        User user = createUser();

        tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), UUID.randomUUID()));

        assertThat(
                tokenRepository.findUserIdByTokenHash(
                        "a".repeat(64)))
                .contains(user.getId());
    }

    @Test
    void shouldRejectDuplicateTokenHash() {

        User user = createUser();

        tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), UUID.randomUUID()));

        assertThatThrownBy(() -> tokenRepository.saveAndFlush(
                createToken(
                        user,
                        "a".repeat(64),
                        UUID.randomUUID())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectInvalidTokenHash() {

        User user = createUser();

        assertThatThrownBy(() -> tokenRepository.saveAndFlush(
                createToken(
                        user,
                        "invalid-hash",
                        UUID.randomUUID())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectExpiryBeforeCreation() {

        User user = createUser();

        RefreshToken token = createToken(
                user,
                "a".repeat(64),
                UUID.randomUUID());

        token.setExpiresAt(
                token.getCreatedAt().minusSeconds(60));

        assertThatThrownBy(() -> tokenRepository.saveAndFlush(token))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRetrieveTokensByUser() {

        User user = createUser();

        tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), UUID.randomUUID()));

        tokenRepository.saveAndFlush(
                createToken(user, "b".repeat(64), UUID.randomUUID()));

        assertThat(
                tokenRepository.findByUser_Id(user.getId())).hasSize(2);

        assertThat(
                tokenRepository.countByUser_Id(user.getId())).isEqualTo(2);
    }

    @Test
    void shouldRetrieveTokensByFamily() {

        User user = createUser();
        UUID familyId = UUID.randomUUID();

        tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), familyId));

        tokenRepository.saveAndFlush(
                createToken(user, "b".repeat(64), familyId));

        tokenRepository.saveAndFlush(
                createToken(user, "c".repeat(64), UUID.randomUUID()));

        assertThat(
                tokenRepository.findByFamilyId(familyId)).hasSize(2);
    }

    @Test
    void shouldRetrieveOnlyActiveTokens() {

        User user = createUser();

        RefreshToken active = createToken(
                user, "a".repeat(64), UUID.randomUUID());

        RefreshToken revoked = createToken(
                user, "b".repeat(64), UUID.randomUUID());

        revoked.revoke();

        RefreshToken expired = createToken(
                user, "c".repeat(64), UUID.randomUUID());

        expired.setCreatedAt(
                Instant.now().minus(10, ChronoUnit.DAYS));

        expired.setExpiresAt(
                Instant.now().minus(3, ChronoUnit.DAYS));

        tokenRepository.saveAndFlush(active);
        tokenRepository.saveAndFlush(revoked);
        tokenRepository.saveAndFlush(expired);

        assertThat(
                tokenRepository.findActiveTokensByUserId(
                        user.getId(),
                        Instant.now()))
                .extracting(RefreshToken::getTokenHash)
                .containsExactly("a".repeat(64));
    }

    @Test
    void shouldRevokeEntireTokenFamily() {

        User user = createUser();
        UUID familyId = UUID.randomUUID();

        tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), familyId));

        tokenRepository.saveAndFlush(
                createToken(user, "b".repeat(64), familyId));

        tokenRepository.saveAndFlush(
                createToken(user, "c".repeat(64), UUID.randomUUID()));

        int revokedCount = tokenRepository.revokeTokenFamily(
                familyId,
                Instant.now());

        assertThat(revokedCount).isEqualTo(2);

        assertThat(tokenRepository.findByFamilyId(familyId))
                .allMatch(RefreshToken::isRevoked);

        assertThat(
                tokenRepository.findActiveTokensByUserId(
                        user.getId(),
                        Instant.now()))
                .hasSize(1);
    }

    @Test
    void shouldRevokeAllTokensForUser() {

        User firstUser = createUser();
        User secondUser = createUser();

        tokenRepository.saveAndFlush(
                createToken(
                        firstUser, "a".repeat(64), UUID.randomUUID()));

        tokenRepository.saveAndFlush(
                createToken(
                        firstUser, "b".repeat(64), UUID.randomUUID()));

        tokenRepository.saveAndFlush(
                createToken(
                        secondUser, "c".repeat(64), UUID.randomUUID()));

        int revokedCount = tokenRepository.revokeAllUserTokens(
                firstUser.getId(),
                Instant.now());

        assertThat(revokedCount).isEqualTo(2);

        assertThat(
                tokenRepository.findActiveTokensByUserId(
                        firstUser.getId(),
                        Instant.now()))
                .isEmpty();

        assertThat(
                tokenRepository.findActiveTokensByUserId(
                        secondUser.getId(),
                        Instant.now()))
                .hasSize(1);
    }

    @Test
    void shouldLinkRotatedTokenToReplacement() {

        User user = createUser();
        UUID familyId = UUID.randomUUID();

        RefreshToken original = tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), familyId));

        RefreshToken replacement = tokenRepository.saveAndFlush(
                createToken(user, "b".repeat(64), familyId));

        original.revoke();
        original.setReplacedByToken(replacement);

        tokenRepository.saveAndFlush(original);
        entityManager.clear();

        RefreshToken retrieved = tokenRepository
                .findById(original.getId())
                .orElseThrow();

        assertThat(retrieved.isRevoked()).isTrue();

        assertThat(retrieved.getReplacedByToken().getId())
                .isEqualTo(replacement.getId());
    }

    @Test
    void shouldRetrieveTokenWithWriteLock() {

        User user = createUser();

        tokenRepository.saveAndFlush(
                createToken(user, "a".repeat(64), UUID.randomUUID()));

        entityManager.clear();

        assertThat(
                tokenRepository.findByTokenHashForUpdate(
                        "a".repeat(64)))
                .isPresent();
    }
}