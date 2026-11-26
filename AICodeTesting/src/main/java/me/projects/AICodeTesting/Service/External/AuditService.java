package me.projects.AICodeTesting.Service.External;

import me.projects.AICodeTesting.Dto.ResponseDTO.UserActivityDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserChatHistoryDTO;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;

@Service
public class AuditService {

    private final WebClient webClient;

    public AuditService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.baseUrl("http://AUDIT").build();
    }

    public List<UserActivityDTO> getUserActivities(String userId) {
        return webClient.get()
                .uri("/api/audit/activities/user/{userId}", userId)
                .retrieve()
                .bodyToFlux(UserActivityDTO.class)
                .collectList()
                .block();
    }

    public List<UserChatHistoryDTO> getUserChatHistory(String userId) {
        return webClient.get()
                .uri("/api/audit/activities/user/{userId}/chat-history", userId)
                .retrieve()
                .bodyToFlux(UserChatHistoryDTO.class)
                .collectList()
                .block();
    }

    public UserAuditSummaryDTO getUserAuditSummary(String userId) {
        return webClient.get()
                .uri("/api/audit/activities/user/{userId}/summary", userId)
                .retrieve()
                .bodyToMono(UserAuditSummaryDTO.class)
                .block();
    }
}
