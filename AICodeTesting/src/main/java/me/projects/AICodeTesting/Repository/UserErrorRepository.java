package me.projects.AICodeTesting.Repository;

import me.projects.AICodeTesting.Entity.UserError;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface UserErrorRepository extends JpaRepository<UserError, String> {

    @Modifying
    @Query(value = """
            INSERT INTO user_errors (user_id, ip, endpoint, error_type, status_code, reason, updated_at)
            VALUES (:userId, :ip, :endpoint, :errorType, :statusCode, :reason, :updatedAt)
            ON DUPLICATE KEY UPDATE
                ip = VALUES(ip),
                endpoint = VALUES(endpoint),
                error_type = VALUES(error_type),
                status_code = VALUES(status_code),
                reason = VALUES(reason),
                updated_at = VALUES(updated_at)
            """, nativeQuery = true)
    void upsertUserError(
            @Param("userId") String userId,
            @Param("ip") String ip,
            @Param("endpoint") String endpoint,
            @Param("errorType") String errorType,
            @Param("statusCode") int statusCode,
            @Param("reason") String reason,
            @Param("updatedAt") LocalDateTime updatedAt);
}
