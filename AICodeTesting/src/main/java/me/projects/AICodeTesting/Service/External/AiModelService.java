package me.projects.AICodeTesting.Service.External;

import me.projects.AICodeTesting.Dto.RequestDTO.UserChat;
import me.projects.AICodeTesting.Dto.RequestDTO.UserChatRequest;
import me.projects.AICodeTesting.Exception.AiStreamingException;
import me.projects.AICodeTesting.Exception.ExternalServiceException;
import me.projects.AICodeTesting.Exception.ValidationSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

@Service
public class AiModelService {
    private static final String SERVICE_NAME = "AiModel";
    private final RestClient restClient;

    public AiModelService(
            RestClient.Builder restClientBuilder,
            @Value("${services.aimodel.url:http://localhost:8170}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    public StreamingResponseBody guestCodeChat(UserChatRequest userChatRequest) {
        ValidationSupport.requireValidChatRequest(userChatRequest);
        return streamExchange(restClient.post()
                .uri("/api/AiModel/guest/Codechat")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_NDJSON)
                .body(userChatRequest));
    }

    public StreamingResponseBody Codechat(UserChat userChat, String userId) {
        ValidationSupport.requireNonNull(userChat, "userChat");
        ValidationSupport.requireNonBlank(userId, "userId");
        return streamExchange(restClient.post()
                .uri("/api/AiModel/Codechat")
                .header("X-User-Auth", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_NDJSON)
                .body(userChat));
    }

    public StreamingResponseBody chat(String chat, String userId) {
        ValidationSupport.requireNonBlank(chat, "chat");
        ValidationSupport.requireNonBlank(userId, "userId");
        return streamExchange(restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/AiModel/chat")
                        .queryParam("uinput", chat)
                        .build())
                .header("X-User-Auth", userId)
                .accept(MediaType.TEXT_EVENT_STREAM));
    }

    private StreamingResponseBody streamExchange(RestClient.RequestHeadersSpec<?> requestSpec) {
        return outputStream -> {
            try {
                requestSpec.exchange((request, response) -> {
                    streamResponse(response, outputStream);
                    return null;
                });
            } catch (RestClientResponseException ex) {
                throw ex;
            } catch (RestClientException ex) {
                throw new ExternalServiceException(
                        SERVICE_NAME,
                        HttpStatus.BAD_GATEWAY,
                        "Failed to communicate with " + SERVICE_NAME + " service",
                        ex);
            }
        };
    }

    private static void streamResponse(ClientHttpResponse response, OutputStream outputStream) throws IOException {
        if (response.getStatusCode().isError()) {
            throw new RestClientResponseException(
                    "AiModel request failed with status " + response.getStatusCode(),
                    response.getStatusCode(),
                    response.getStatusText(),
                    response.getHeaders(),
                    response.getBody().readAllBytes(),
                    null);
        }
        try (InputStream inputStream = response.getBody()) {
            byte[] buffer = new byte[1024];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
                outputStream.flush();
            }
        } catch (IOException ex) {
            throw new AiStreamingException("Error streaming response from AiModel service", ex);
        }
    }

}
