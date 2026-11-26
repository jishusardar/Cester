package me.projects.audit.Entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persists a single user activity record including token usage, remaining balance, and chat history.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "user_activities",
        indexes = {
                @Index(name = "idx_user_activities_user_id", columnList = "userId"),
                @Index(name = "idx_user_activities_created_at", columnList = "createdAt")
        }
)
public class UserActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String activityId;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = false, length = 64)
    private String activityType;

    @Column(precision = 19, scale = 4)
    private BigDecimal tokenUsedNow;

    @Column(precision = 19, scale = 4)
    private BigDecimal tokenLeft;

    @Lob
    private String userPrompt;

    @Lob
    private String codeSnippet;

    @Lob
    private String aiResponse;

    @Lob
    private String userChatHistory;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
