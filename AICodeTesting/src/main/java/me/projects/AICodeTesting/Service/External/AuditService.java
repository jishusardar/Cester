package me.projects.AICodeTesting.Service.External;

import me.projects.AICodeTesting.Dto.ResponseDTO.UserActivityDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserChatHistoryDTO;
import me.projects.AICodeTesting.Exception.ValidationSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class AuditService {

    private static final String SERVICE_NAME = "Audit";
    private final RestClient restClient;

    public AuditService(
            RestClient.Builder restClientBuilder,
            @Value("${services.audit.url:http://localhost:8236}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    public List<UserActivityDTO> getUserActivities(String userId) {
        ValidationSupport.requireNonBlank(userId, "userId");
        return ExternalServiceSupport.execute(
                SERVICE_NAME,
                "No audit activities found for user: " + userId,
                () -> restClient.get()
                        .uri("/api/audit/activities/user/{userId}", userId)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {}));
    }

    public List<UserChatHistoryDTO> getUserChatHistory(String userId) {
        ValidationSupport.requireNonBlank(userId, "userId");
        return ExternalServiceSupport.execute(
                SERVICE_NAME,
                "No chat history found for user: " + userId,
                () -> restClient.get()
                        .uri("/api/audit/activities/user/{userId}/chat-history", userId)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {}));
    }

    public UserAuditSummaryDTO getUserAuditSummary(String userId) {
        ValidationSupport.requireNonBlank(userId, "userId");
        return ExternalServiceSupport.execute(
                SERVICE_NAME,
                "Audit summary not found for user: " + userId,
                () -> restClient.get()
                        .uri("/api/audit/activities/user/{userId}/summary", userId)
                        .retrieve()
                        .body(UserAuditSummaryDTO.class));
    }
}
