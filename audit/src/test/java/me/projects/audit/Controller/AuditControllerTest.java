package me.projects.audit.Controller;

import me.projects.audit.DTO.UserAuditEventDTO;
import me.projects.audit.Repository.UserActivityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class AuditControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserActivityRepository userActivityRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        userActivityRepository.deleteAll();
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void shouldCreateAndQueryUserActivitiesChatHistoryAndSummary() throws Exception {
        UserAuditEventDTO event = new UserAuditEventDTO();
        event.setActivityId("http-act-1");
        event.setUserId("user-http");
        event.setActivityType("CODE_CHAT");
        event.setTokenUsedNow(new BigDecimal("0.5"));
        event.setTokenLeft(new BigDecimal("9.5"));
        event.setUserPrompt("Fix bug");
        event.setCodeSnippet("int x = 1/0;");
        event.setAiResponse("Avoid dividing by zero.");
        event.setUserChatHistory("[{\"role\":\"USER\",\"content\":\"Fix bug\"}]");

        mockMvc.perform(post("/api/audit/activities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.activityId").value("http-act-1"))
                .andExpect(jsonPath("$.tokenUsedNow").value(0.5))
                .andExpect(jsonPath("$.tokenLeft").value(9.5));

        mockMvc.perform(get("/api/audit/activities/user/user-http"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value("user-http"))
                .andExpect(jsonPath("$[0].userChatHistory").exists());

        mockMvc.perform(get("/api/audit/activities/user/user-http/chat-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userPrompt").value("Fix bug"))
                .andExpect(jsonPath("$[0].aiResponse").value("Avoid dividing by zero."));

        mockMvc.perform(get("/api/audit/activities/user/user-http/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenLeft").value(9.5))
                .andExpect(jsonPath("$.totalTokensUsed").value(0.5))
                .andExpect(jsonPath("$.totalActivities").value(1));
    }
}
