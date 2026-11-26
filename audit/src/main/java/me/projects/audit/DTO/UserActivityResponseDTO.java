package me.projects.audit.DTO;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserActivityResponseDTO {
    private Long id;
    private String activityId;
    private String userId;
    private String activityType;
    private BigDecimal tokenUsedNow;
    private BigDecimal tokenLeft;
    private String userPrompt;
    private String codeSnippet;
    private String aiResponse;
    private String userChatHistory;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
