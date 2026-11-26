package me.projects.AICodeTesting.Controller;

import me.projects.AICodeTesting.Dto.RequestDTO.UserChatRequest;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserActivityDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserChatHistoryDTO;
import me.projects.AICodeTesting.Service.Testing.TestingService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

@RestController
@RequestMapping("/api/testing")
public class TestingController {
    private TestingService testingService;

    public TestingController(TestingService testingService) {
        this.testingService = testingService;
    }
    @GetMapping("/home")
    public String Home(@AuthenticationPrincipal OidcUser oidcUser){
        return "Welcome Home "+oidcUser.getFullName();
    }

    @PostMapping(value = "/code/Codetalk", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<Flux<String>> CodeTalkingModel(
            @RequestBody UserChatRequest userChatRequest,
            @AuthenticationPrincipal OidcUser oidcUser) {
        Flux<String> res = testingService.getUserResponseFromCode(userChatRequest, oidcUser.getSubject());
        return ResponseEntity.ok(res);
    }

    @GetMapping(value = "/code/talk", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<Flux<String>> TalkingModel(
            @RequestParam("input") String codes,
            @AuthenticationPrincipal OidcUser oidcUser) {
        Flux<String> res = testingService.getUserResponse(codes, oidcUser.getSubject());
        return ResponseEntity.ok(res);
    }

    @GetMapping("/audit/activities")
    public ResponseEntity<List<UserActivityDTO>> getUserActivities(@AuthenticationPrincipal OidcUser oidcUser) {
        return ResponseEntity.ok(testingService.getUserActivities(oidcUser.getSubject()));
    }

    @GetMapping("/audit/chat-history")
    public ResponseEntity<List<UserChatHistoryDTO>> getUserChatHistory(@AuthenticationPrincipal OidcUser oidcUser) {
        return ResponseEntity.ok(testingService.getUserChatHistory(oidcUser.getSubject()));
    }

    @GetMapping("/audit/summary")
    public ResponseEntity<UserAuditSummaryDTO> getUserAuditSummary(@AuthenticationPrincipal OidcUser oidcUser) {
        return ResponseEntity.ok(testingService.getUserAuditSummary(oidcUser.getSubject()));
    }
}
