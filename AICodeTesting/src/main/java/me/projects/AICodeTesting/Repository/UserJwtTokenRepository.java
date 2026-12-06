package me.projects.AICodeTesting.Repository;

import me.projects.AICodeTesting.Entity.UserJwtToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface UserJwtTokenRepository extends JpaRepository<UserJwtToken, String> {

    Optional<UserJwtToken> findByJti(String jti);

    Optional<UserJwtToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query(value = """
            INSERT INTO user_jwt_tokens (user_id, jti, token_hash, issued_at, expires_at, revoked, revoked_at)
            VALUES (:userId, :jti, :tokenHash, :issuedAt, :expiresAt, false, NULL)
            ON DUPLICATE KEY UPDATE
                jti = VALUES(jti),
                token_hash = VALUES(token_hash),
                issued_at = VALUES(issued_at),
                expires_at = VALUES(expires_at),
                revoked = false,
                revoked_at = NULL
            """, nativeQuery = true)
    void upsertToken(
            @Param("userId") String userId,
            @Param("jti") String jti,
            @Param("tokenHash") String tokenHash,
            @Param("issuedAt") LocalDateTime issuedAt,
            @Param("expiresAt") LocalDateTime expiresAt);

    @Modifying
    @Query("UPDATE UserJwtToken t SET t.revoked = true, t.revokedAt = :revokedAt WHERE t.userId = :userId")
    void revokeByUserId(@Param("userId") String userId, @Param("revokedAt") LocalDateTime revokedAt);
}
