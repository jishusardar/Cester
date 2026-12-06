package me.projects.AICodeTesting.Service.External;
import me.projects.AICodeTesting.Dto.RequestDTO.UserRequestDTO;
import me.projects.AICodeTesting.Dto.RequestDTO.UserResponseDTO;
import me.projects.AICodeTesting.Exception.ValidationSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Service
public class UserService {

    private static final String SERVICE_NAME = "UserManagement";
    private final RestClient restClient;

    public UserService(
            RestClient.Builder restClientBuilder,
            @Value("${services.usermanagement.url:http://localhost:9090}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    public UserResponseDTO SaveUser(String microservice, UserRequestDTO userRequestDTO) {
        ValidationSupport.requireNonBlank(microservice, "microservice");
        ValidationSupport.requireNonNull(userRequestDTO, "userRequestDTO");
        ValidationSupport.requireNonBlank(userRequestDTO.getProviderSubject(), "providerSubject");
        return ExternalServiceSupport.execute(
                SERVICE_NAME,
                "User resource not found during save",
                () -> restClient.post()
                        .uri("/api/users/save")
                        .header("X-Microservice-Name", microservice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(userRequestDTO)
                        .retrieve()
                        .body(UserResponseDTO.class));
    }

    public String getUserBySubject(String microservice, String subject, String usersubject) {
        ValidationSupport.requireNonBlank(microservice, "microservice");
        ValidationSupport.requireNonBlank(subject, "subject");
        ValidationSupport.requireNonBlank(usersubject, "usersubject");
        return ExternalServiceSupport.execute(
                SERVICE_NAME,
                "User not found for subject: " + usersubject,
                () -> restClient.get()
                        .uri("/api/users/{usersubject}", usersubject)
                        .header("X-Microservice-Name", microservice)
                        .header("X-User-Auth", subject)
                        .retrieve()
                        .body(String.class));
    }

    public BigDecimal getUserCredits(String microservice, String subject) {
        ValidationSupport.requireNonBlank(microservice, "microservice");
        ValidationSupport.requireNonBlank(subject, "subject");
        return ExternalServiceSupport.execute(
                SERVICE_NAME,
                "User credits not found for subject: " + subject,
                () -> restClient.get()
                        .uri("/api/users/credits")
                        .header("X-Microservice-Name", microservice)
                        .header("X-User-Auth", subject)
                        .retrieve()
                        .body(BigDecimal.class));
    }
}
