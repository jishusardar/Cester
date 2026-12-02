package me.projects.AICodeTesting.Service.External;

import me.projects.AICodeTesting.Dto.RequestDTO.UserChat;
import me.projects.AICodeTesting.Dto.RequestDTO.UserChatRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

@Service
public class AiModelService {
    private final RestClient restClient;

    public AiModelService(
            RestClient.Builder restClientBuilder,
            @Value("${services.aimodel.url:http://localhost:8170}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }
    public StreamingResponseBody guestCodeChat(UserChatRequest userChatRequest){
        return outputStream -> restClient.post()
                .uri("/api/AiModel/guest/Codechat")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM,MediaType.APPLICATION_NDJSON)
                .body(userChatRequest)
                .exchange((request,response)->{
                    streamResponse(response,outputStream);
                    return null;
                });
    }
    public StreamingResponseBody Codechat(UserChat userChat, String userId) {
        return outputStream -> restClient.post()
                .uri("/api/AiModel/Codechat")
                .header("X-User-Auth", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_NDJSON)
                .body(userChat)
                .exchange((request, response) -> {
                    streamResponse(response, outputStream);
                    return null;
                });
    }

    public StreamingResponseBody chat(String chat, String userId) {
        return outputStream -> restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/AiModel/chat")
                        .queryParam("uinput", chat)
                        .build())
                .header("X-User-Auth", userId)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange((request, response) -> {
                    streamResponse(response, outputStream);
                    return null;
                });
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
        InputStream inputStream = response.getBody();
        byte[] buffer = new byte[1024];
        int bytesRead;
        while ((bytesRead = inputStream.read(buffer)) != -1) {
            outputStream.write(buffer, 0, bytesRead);
            outputStream.flush();
        }
    }

}
