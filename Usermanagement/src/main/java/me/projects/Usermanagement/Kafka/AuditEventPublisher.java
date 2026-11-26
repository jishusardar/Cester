package me.projects.Usermanagement.Kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.projects.Usermanagement.DTo.UserAuditEventDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Publishes user activity and updated credit balance events to the audit Kafka topic.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${kafka.topics.user-audit-events}")
    private String userAuditTopic;

    public void publishAuditEvent(UserAuditEventDTO event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(userAuditTopic, event.getUserId(), payload);
        } catch (JacksonException e) {
            log.error("Failed to serialize audit event for user {}: {}", event.getUserId(), e.getMessage());
        }
    }
}
