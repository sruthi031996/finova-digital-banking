package com.finova.banking.security.repository;

import com.finova.banking.security.entity.RefreshToken;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Query("""
            SELECT t.user.id
            FROM RefreshToken t
            WHERE t.tokenHash = :tokenHash
            """)
    Optional<UUID> findUserIdByTokenHash(
            @Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT t
            FROM RefreshToken t
            WHERE t.tokenHash = :tokenHash
            """)
    Optional<RefreshToken> findByTokenHashForUpdate(
            @Param("tokenHash") String tokenHash);

    List<RefreshToken> findByUser_Id(UUID userId);

    List<RefreshToken> findByFamilyId(UUID familyId);

    long countByUser_Id(UUID userId);

    @Query("""
            SELECT t
            FROM RefreshToken t
            WHERE t.user.id = :userId
              AND t.revokedAt IS NULL
              AND t.expiresAt > :now
            """)
    List<RefreshToken> findActiveTokensByUserId(
            @Param("userId") UUID userId,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE RefreshToken t
            SET t.revokedAt = :revokedAt
            WHERE t.familyId = :familyId
              AND t.revokedAt IS NULL
            """)
    int revokeTokenFamily(
            @Param("familyId") UUID familyId,
            @Param("revokedAt") Instant revokedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE RefreshToken t
            SET t.revokedAt = :revokedAt
            WHERE t.user.id = :userId
              AND t.revokedAt IS NULL
            """)
    int revokeAllUserTokens(
            @Param("userId") UUID userId,
            @Param("revokedAt") Instant revokedAt);
}