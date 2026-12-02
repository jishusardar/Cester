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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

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
        return hasEnoughCredits(id, new BigDecimal("0.5"));
    }

    public boolean hasEnoughCredits(String id, BigDecimal requiredCredits) {
        BigDecimal credits = userService.getUserCredits("AICODETESTING", id);
        return credits != null && credits.compareTo(requiredCredits) >= 0;
    }
    public StreamingResponseBody getUserResponseFromCode(UserChatRequest userChatRequest, String userId) {
        UserChat userChat = new UserChat(userId, userChatRequest.getCode(), userChatRequest.getUserInput());
        return aiModelService.Codechat(userChat,userId);
    }
    public StreamingResponseBody getUserResponse(String chat, String userId) {
        return aiModelService.chat(chat,userId);
    }
    public StreamingResponseBody guestUserResponseFromCode(UserChatRequest userChatRequest){
        return aiModelService.guestCodeChat(userChatRequest);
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
