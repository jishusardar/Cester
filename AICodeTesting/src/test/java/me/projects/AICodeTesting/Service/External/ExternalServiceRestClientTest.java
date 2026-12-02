package me.projects.AICodeTesting.Service.External;

import me.projects.AICodeTesting.Dto.RequestDTO.UserChat;
import me.projects.AICodeTesting.Dto.RequestDTO.UserRequestDTO;
import me.projects.AICodeTesting.Dto.RequestDTO.UserResponseDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserActivityDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserChatHistoryDTO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadGateway;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ExternalServiceRestClientTest {

    @Test
    void userServiceUsesRestClientForSaveSubjectAndCredits() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UserService userService = new UserService(builder, "http://localhost:9090");

        server.expect(requestTo("http://localhost:9090/api/users/save"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Microservice-Name", "AICODETESTING"))
                .andRespond(withSuccess("{\"Name\":\"Ada\",\"Message\":\"Saved\"}", MediaType.APPLICATION_JSON));

        server.expect(requestTo("http://localhost:9090/api/users/sub-1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Microservice-Name", "AICODETESTING"))
                .andExpect(header("X-User-Auth", "auth-sub"))
                .andRespond(withSuccess("sub-1", MediaType.TEXT_PLAIN));

        server.expect(requestTo("http://localhost:9090/api/users/credits"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Microservice-Name", "AICODETESTING"))
                .andExpect(header("X-User-Auth", "auth-sub"))
                .andRespond(withSuccess("12.5", MediaType.APPLICATION_JSON));

        UserRequestDTO request = new UserRequestDTO();
        request.setName("Ada");
        request.setUserEmail("ada@example.com");
        request.setProviderSubject("sub-1");

        UserResponseDTO saved = userService.SaveUser("AICODETESTING", request);
        String subject = userService.getUserBySubject("AICODETESTING", "auth-sub", "sub-1");
        BigDecimal credits = userService.getUserCredits("AICODETESTING", "auth-sub");

        assertThat(saved.getName()).isEqualTo("Ada");
        assertThat(saved.getMessage()).isEqualTo("Saved");
        assertThat(subject).isEqualTo("sub-1");
        assertThat(credits).isEqualByComparingTo("12.5");
        server.verify();
    }

    @Test
    void auditServiceUsesRestClientForActivitiesHistoryAndSummary() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AuditService auditService = new AuditService(builder, "http://localhost:8234");

        server.expect(requestTo("http://localhost:8234/api/audit/activities/user/user-1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"activityId\":\"act-1\",\"userId\":\"user-1\"}]", MediaType.APPLICATION_JSON));

        server.expect(requestTo("http://localhost:8234/api/audit/activities/user/user-1/chat-history"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"activityId\":\"act-1\",\"aiResponse\":\"ok\"}]", MediaType.APPLICATION_JSON));

        server.expect(requestTo("http://localhost:8234/api/audit/activities/user/user-1/summary"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"userId\":\"user-1\",\"tokenLeft\":4.5,\"totalActivities\":3}", MediaType.APPLICATION_JSON));

        List<UserActivityDTO> activities = auditService.getUserActivities("user-1");
        List<UserChatHistoryDTO> history = auditService.getUserChatHistory("user-1");
        UserAuditSummaryDTO summary = auditService.getUserAuditSummary("user-1");

        assertThat(activities).hasSize(1);
        assertThat(activities.get(0).getActivityId()).isEqualTo("act-1");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getAiResponse()).isEqualTo("ok");
        assertThat(summary.getUserId()).isEqualTo("user-1");
        assertThat(summary.getTokenLeft()).isEqualByComparingTo("4.5");
        assertThat(summary.getTotalActivities()).isEqualTo(3);
        server.verify();
    }

    @Test
    void aiModelServiceStreamsSseAndPropagatesHttpErrorsViaRestClient() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AiModelService aiModelService = new AiModelService(builder, "http://localhost:8170");

        server.expect(requestTo("http://localhost:8170/api/AiModel/Codechat"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-User-Auth", "user-1"))
                .andRespond(withSuccess("data:hello \n\ndata:world\n\n", MediaType.TEXT_EVENT_STREAM));

        server.expect(requestTo("http://localhost:8170/api/AiModel/chat?uinput=ping"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-User-Auth", "user-1"))
                .andRespond(withSuccess("data:pong\n\n", MediaType.TEXT_EVENT_STREAM));

        server.expect(requestTo("http://localhost:8170/api/AiModel/chat?uinput=fail"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withBadGateway());

        ByteArrayOutputStream codeOut = new ByteArrayOutputStream();
        aiModelService.Codechat(new UserChat("user-1", "code", "explain"), "user-1").writeTo(codeOut);
        assertThat(codeOut.toString(StandardCharsets.UTF_8)).isEqualTo("data:hello \n\ndata:world\n\n");

        ByteArrayOutputStream chatOut = new ByteArrayOutputStream();
        aiModelService.chat("ping", "user-1").writeTo(chatOut);
        assertThat(chatOut.toString(StandardCharsets.UTF_8)).isEqualTo("data:pong\n\n");

        assertThatThrownBy(() -> aiModelService.chat("fail", "user-1").writeTo(new ByteArrayOutputStream()))
                .isInstanceOf(RestClientResponseException.class);

        server.verify();
    }
}
