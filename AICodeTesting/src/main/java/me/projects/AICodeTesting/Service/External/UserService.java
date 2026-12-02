package me.projects.AICodeTesting.Service.External;
import me.projects.AICodeTesting.Dto.RequestDTO.UserRequestDTO;
import me.projects.AICodeTesting.Dto.RequestDTO.UserResponseDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Service
public class UserService {

    private final RestClient restClient;

    public UserService(
            RestClient.Builder restClientBuilder,
            @Value("${services.usermanagement.url:http://localhost:9090}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    public UserResponseDTO SaveUser(String microservice, UserRequestDTO userRequestDTO) {
        return restClient.post()
                .uri("/api/users/save")
                .header("X-Microservice-Name", microservice)
                .contentType(MediaType.APPLICATION_JSON)
                .body(userRequestDTO)
                .retrieve()
                .body(UserResponseDTO.class);
    }

    public String getUserBySubject(String microservice, String subject, String usersubject) {
        return restClient.get()
                .uri("/api/users/{usersubject}", usersubject)
                .header("X-Microservice-Name", microservice)
                .header("X-User-Auth", subject)
                .retrieve()
                .body(String.class);
    }

    public BigDecimal getUserCredits(String microservice, String subject) {
        return restClient.get()
                .uri("/api/users/credits")
                .header("X-Microservice-Name", microservice)
                .header("X-User-Auth", subject)
                .retrieve()
                .body(BigDecimal.class);
    }
}
