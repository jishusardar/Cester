package me.projects.audit.Service;

import me.projects.audit.DTO.UserActivityResponseDTO;
import me.projects.audit.DTO.UserAuditEventDTO;
import me.projects.audit.DTO.UserAuditSummaryDTO;
import me.projects.audit.DTO.UserChatHistoryItemDTO;
import me.projects.audit.Repository.UserActivityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class AuditServiceTest {

    @Autowired
    private AuditService auditService;

    @Autowired
    private UserActivityRepository userActivityRepository;

    @BeforeEach
    void setUp() {
        userActivityRepository.deleteAll();
    }

    @Test
    void shouldMergeChatActivityAndCreditBalanceByActivityId() {
        String activityId = "act-101";
        LocalDateTime now = LocalDateTime.now();

        UserAuditEventDTO chatEvent = new UserAuditEventDTO(
                activityId,
                "user-1",
                "CODE_CHAT",
                new BigDecimal("0.5000"),
                null,
                "Why is NPE thrown here?",
                "String s = null; s.length();",
                "Check for null before calling length().",
                "[{\"role\":\"USER\",\"content\":\"Why is NPE thrown here?\"},{\"role\":\"ASSISTANT_CODE_MENTOR\",\"content\":\"Check for null before calling length().\"}]",
                now
        );
        auditService.recordOrMergeActivity(chatEvent);

        UserAuditEventDTO balanceEvent = new UserAuditEventDTO(
                activityId,
                "user-1",
                "CREDIT_DEDUCTION",
                new BigDecimal("0.5000"),
                new BigDecimal("9.5000"),
                null,
                null,
                null,
                null,
                now.plusSeconds(1)
        );
        UserActivityResponseDTO merged = auditService.recordOrMergeActivity(balanceEvent);

        assertThat(merged.getActivityId()).isEqualTo(activityId);
        assertThat(merged.getActivityType()).isEqualTo("CODE_CHAT");
        assertThat(merged.getTokenUsedNow()).isEqualByComparingTo("0.5000");
        assertThat(merged.getTokenLeft()).isEqualByComparingTo("9.5000");
        assertThat(merged.getUserPrompt()).isEqualTo("Why is NPE thrown here?");
        assertThat(merged.getCodeSnippet()).contains("s.length()");
        assertThat(merged.getAiResponse()).contains("Check for null");
        assertThat(merged.getUserChatHistory()).contains("ASSISTANT_CODE_MENTOR");
        assertThat(userActivityRepository.count()).isEqualTo(1);
    }

    @Test
    void shouldMergeWhenCreditBalanceArrivesBeforeChatEvent() {
        String activityId = "act-102";

        UserAuditEventDTO balanceEvent = new UserAuditEventDTO(
                activityId,
                "user-2",
                "CREDIT_DEDUCTION",
                new BigDecimal("0.1000"),
                new BigDecimal("9.9000"),
                null,
                null,
                null,
                null,
                LocalDateTime.now()
        );
        auditService.recordOrMergeActivity(balanceEvent);

        UserAuditEventDTO chatEvent = new UserAuditEventDTO(
                activityId,
                "user-2",
                "CHAT",
                new BigDecimal("0.1000"),
                null,
                "Explain Java streams",
                null,
                "Streams process sequences of elements declaratively.",
                "[{\"role\":\"USER\",\"content\":\"Explain Java streams\"}]",
                LocalDateTime.now()
        );
        UserActivityResponseDTO merged = auditService.recordOrMergeActivity(chatEvent);

        assertThat(merged.getActivityType()).isEqualTo("CHAT");
        assertThat(merged.getTokenUsedNow()).isEqualByComparingTo("0.1000");
        assertThat(merged.getTokenLeft()).isEqualByComparingTo("9.9000");
        assertThat(merged.getUserPrompt()).isEqualTo("Explain Java streams");
        assertThat(merged.getAiResponse()).contains("declaratively");
    }

    @Test
    void shouldReturnChatHistoryAndSummaryForUser() {
        auditService.recordOrMergeActivity(new UserAuditEventDTO(
                "act-login",
                "user-3",
                "USER_REGISTERED",
                BigDecimal.ZERO,
                new BigDecimal("10.0000"),
                null,
                null,
                null,
                null,
                LocalDateTime.now().minusMinutes(5)
        ));
        auditService.recordOrMergeActivity(new UserAuditEventDTO(
                "act-chat",
                "user-3",
                "CHAT",
                new BigDecimal("0.1000"),
                new BigDecimal("9.9000"),
                "Hello",
                null,
                "Hi there!",
                "[{\"role\":\"USER\",\"content\":\"Hello\"}]",
                LocalDateTime.now()
        ));

        List<UserChatHistoryItemDTO> chatHistory = auditService.getUserChatHistory("user-3");
        UserAuditSummaryDTO summary = auditService.getUserSummary("user-3");

        assertThat(chatHistory).hasSize(1);
        assertThat(chatHistory.get(0).getActivityId()).isEqualTo("act-chat");
        assertThat(chatHistory.get(0).getTokenLeft()).isEqualByComparingTo("9.9000");

        assertThat(summary.getTotalActivities()).isEqualTo(2);
        assertThat(summary.getTotalTokensUsed()).isEqualByComparingTo("0.1000");
        assertThat(summary.getTokenLeft()).isEqualByComparingTo("9.9000");
    }

    @Test
    void shouldRejectBlankUserId() {
        UserAuditEventDTO invalid = new UserAuditEventDTO();
        invalid.setUserId("  ");
        assertThatThrownBy(() -> auditService.recordOrMergeActivity(invalid))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
