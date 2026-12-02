package me.projects.AiModel.DTO;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
public class UserAuditEventDTO {
    private String activityId;
    private String userId;
    private String activityType;
    private BigDecimal tokenUsedNow;
    private BigDecimal tokenLeft;
    private String userPrompt;
    private String codeSnippet;
    private String aiResponse;
    private String userChatHistory;
    private LocalDateTime timestamp;
    public static UserAuditEventDTO from(String activityId,String userId,
                                  String activityType,BigDecimal tokenUsedNow,
                                  String userPrompt,String codeSnippet,String aiResponse,String userChatHistory,
                                  LocalDateTime timestamp){
        UserAuditEventDTO auditEvent=new UserAuditEventDTO();
        auditEvent.setActivityId(activityId);
        auditEvent.setUserId(userId);
        auditEvent.setActivityType(activityType);
        auditEvent.setTokenUsedNow(tokenUsedNow);
        auditEvent.setUserPrompt(userPrompt);
        auditEvent.setCodeSnippet(codeSnippet);
        auditEvent.setAiResponse(aiResponse);
        auditEvent.setUserChatHistory(userChatHistory);
        auditEvent.setTimestamp(timestamp);
        return auditEvent;
    }
}
