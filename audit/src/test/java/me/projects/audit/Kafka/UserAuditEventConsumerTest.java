package me.projects.audit.Kafka;

import me.projects.audit.DTO.UserAuditEventDTO;
import me.projects.audit.Service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UserAuditEventConsumerTest {

    @Mock
    private AuditService auditService;

    @Test
    void shouldDeserializeAndForwardAuditEvent() {
        UserAuditEventConsumer consumer = new UserAuditEventConsumer(new ObjectMapper(), auditService);
        String payload = """
                {
                  "activityId": "act-1",
                  "userId": "sub-123",
                  "activityType": "CODE_CHAT",
                  "tokenUsedNow": 0.5,
                  "tokenLeft": 9.5,
                  "userPrompt": "Debug loop",
                  "codeSnippet": "while(true){}",
                  "aiResponse": "Add break condition",
                  "userChatHistory": "[{\\"role\\":\\"USER\\",\\"content\\":\\"Debug loop\\"}]"
                }
                """;

        consumer.onUserAuditEvent(payload);

        ArgumentCaptor<UserAuditEventDTO> captor = ArgumentCaptor.forClass(UserAuditEventDTO.class);
        verify(auditService).recordOrMergeActivity(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo("sub-123");
        assertThat(captor.getValue().getTokenUsedNow()).isEqualByComparingTo("0.5");
        assertThat(captor.getValue().getTokenLeft()).isEqualByComparingTo("9.5");
        assertThat(captor.getValue().getUserChatHistory()).contains("Debug loop");
    }

    @Test
    void shouldIgnoreMalformedJson() {
        UserAuditEventConsumer consumer = new UserAuditEventConsumer(new ObjectMapper(), auditService);
        consumer.onUserAuditEvent("{invalid-json");
        verifyNoInteractions(auditService);
    }
}
