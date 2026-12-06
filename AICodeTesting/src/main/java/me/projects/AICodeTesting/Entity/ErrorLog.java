package me.projects.AICodeTesting.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Historical error log entry referencing {@link UserError} via {@code user_id}.
 */
@Entity
@Table(name = "error_logs")
@Getter
@Setter
@NoArgsConstructor
public class ErrorLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_error_logs_user_id"))
    private UserError userError;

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

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
