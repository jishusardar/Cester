package me.projects.AICodeTesting.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Latest error snapshot faced by a user, keyed by {@code user_id}.
 */
@Entity
@Table(name = "user_errors")
@Getter
@Setter
@NoArgsConstructor
public class UserError {

    @Id
    @Column(name = "user_id", nullable = false, length = 255)
    private String userId;

    @Column(name = "ip", nullable = false, length = 200)
    private String ip;

    @Column(name = "endpoint", nullable = false, length = 300)
    private String endpoint;

    @Column(name = "error_type", nullable = false, length = 100)
    private String errorType;

    @Column(name = "status_code", nullable = false)
    private Integer statusCode;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
