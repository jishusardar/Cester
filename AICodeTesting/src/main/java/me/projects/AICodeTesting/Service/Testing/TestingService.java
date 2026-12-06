package me.projects.AICodeTesting.Service.Testing;
import me.projects.AICodeTesting.Dto.RequestDTO.*;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserActivityDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserChatHistoryDTO;
import me.projects.AICodeTesting.Exception.InvalidRequestException;
import me.projects.AICodeTesting.Exception.UnauthorizedException;
import me.projects.AICodeTesting.Exception.ValidationSupport;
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

    public UserResponseDTO RegisterAndUpdateUser(OidcUser oidcUser) {
        if (oidcUser == null || oidcUser.getSubject() == null || oidcUser.getSubject().isBlank()) {
            throw new UnauthorizedException("Authenticated OIDC user subject is missing");
        }
        String subject = oidcUser.getSubject();
        UserRequestDTO userdto = new UserRequestDTO();
        userdto.setName(oidcUser.getFullName());
        userdto.setUserEmail(oidcUser.getEmail());
        userdto.setProviderSubject(subject);
        return userService.SaveUser("AICODETESTING", userdto);
    }

    public boolean user_have_credits(String id) {
        return hasEnoughCredits(id, new BigDecimal("0.5"));
    }

    public boolean hasEnoughCredits(String id, BigDecimal requiredCredits) {
        ValidationSupport.requireNonBlank(id, "userId");
        ValidationSupport.requireNonNull(requiredCredits, "requiredCredits");
        if (requiredCredits.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidRequestException("requiredCredits must not be negative");
        }
        BigDecimal credits = userService.getUserCredits("AICODETESTING", id);
        return credits != null && credits.compareTo(requiredCredits) >= 0;
    }

    public StreamingResponseBody getUserResponseFromCode(UserChatRequest userChatRequest, String userId) {
        ValidationSupport.requireValidChatRequest(userChatRequest);
        ValidationSupport.requireNonBlank(userId, "userId");
        UserChat userChat = new UserChat(userId, userChatRequest.getCode(), userChatRequest.getUserInput());
        return aiModelService.Codechat(userChat, userId);
    }

    public StreamingResponseBody getUserResponse(String chat, String userId) {
        ValidationSupport.requireNonBlank(chat, "input");
        ValidationSupport.requireNonBlank(userId, "userId");
        return aiModelService.chat(chat, userId);
    }

    public StreamingResponseBody guestUserResponseFromCode(UserChatRequest userChatRequest) {
        ValidationSupport.requireValidChatRequest(userChatRequest);
        return aiModelService.guestCodeChat(userChatRequest);
    }

    public List<UserActivityDTO> getUserActivities(String userId) {
        ValidationSupport.requireNonBlank(userId, "userId");
        return auditService.getUserActivities(userId);
    }

    public List<UserChatHistoryDTO> getUserChatHistory(String userId) {
        ValidationSupport.requireNonBlank(userId, "userId");
        return auditService.getUserChatHistory(userId);
    }

    public UserAuditSummaryDTO getUserAuditSummary(String userId) {
        ValidationSupport.requireNonBlank(userId, "userId");
        return auditService.getUserAuditSummary(userId);
    }
}
