package me.projects.audit.Kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.projects.audit.DTO.UserAuditEventDTO;
import me.projects.audit.Service.AuditService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Consumes user activity events (chat history, tokens used now, tokens left) from Kafka.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class UserAuditEventConsumer {

    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    @KafkaListener(topics = "${kafka.topics.user-audit-events}", groupId = "${spring.kafka.consumer.group-id}")
    public void onUserAuditEvent(String payload) {
        try {
            UserAuditEventDTO event = objectMapper.readValue(payload, UserAuditEventDTO.class);
            auditService.recordOrMergeActivity(event);
        } catch (JacksonException e) {
            log.error("Failed to parse user audit event payload: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.warn("Ignoring invalid user audit event: {}", e.getMessage());
        }
    }
}
