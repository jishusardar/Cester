package me.projects.AICodeTesting.Service.Testing;
import me.projects.AICodeTesting.Dto.RequestDTO.*;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserActivityDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserChatHistoryDTO;
import me.projects.AICodeTesting.Service.External.AiModelService;
import me.projects.AICodeTesting.Service.External.AuditService;
import me.projects.AICodeTesting.Service.External.UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TestingService {
    private final UserService userService;
    private final AiModelService aiModelService;
    private final AuditService auditService;

    public TestingService(UserService userService, AiModelService aiModelService, AuditService auditService) {
        this.userService = userService;
        this.aiModelService = aiModelService;
        this.auditService = auditService;
    }

    public UserResponseDTO RegisterAndUpdateUser(OidcUser oidcUser){
        String subject =oidcUser.getSubject();
        UserRequestDTO userdto=new UserRequestDTO();
        userdto.setName(oidcUser.getFullName());
        userdto.setUserEmail(oidcUser.getEmail());
        userdto.setProviderSubject(subject);
        return userService.SaveUser("AICODETESTING",userdto);
    }
    public boolean user_have_credits(String id){
        return userService.getUserCredits("AICODETESTING",id).compareTo(new BigDecimal("0.5"))>0;
    }
    public Flux<String> getUserResponseFromCode(UserChatRequest userChatRequest, String userId) {
        UserChat userChat = new UserChat(userId, userChatRequest.getCode(), userChatRequest.getUserInputs());
        return aiModelService.Codechat(userChat,userId);
    }
    public Flux<String> getUserResponse(String chat, String userId) {
        return aiModelService.chat(chat,userId);
    }

    public List<UserActivityDTO> getUserActivities(String userId) {
        return auditService.getUserActivities(userId);
    }

    public List<UserChatHistoryDTO> getUserChatHistory(String userId) {
        return auditService.getUserChatHistory(userId);
    }

    public UserAuditSummaryDTO getUserAuditSummary(String userId) {
        return auditService.getUserAuditSummary(userId);
    }
}
