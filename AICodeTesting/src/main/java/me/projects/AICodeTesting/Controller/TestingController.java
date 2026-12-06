package me.projects.AICodeTesting.Controller;

import me.projects.AICodeTesting.Dto.RequestDTO.UserChatRequest;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserActivityDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserChatHistoryDTO;
import me.projects.AICodeTesting.Exception.UnauthorizedException;
import me.projects.AICodeTesting.Exception.ValidationSupport;
import me.projects.AICodeTesting.Service.Testing.TestingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.util.HtmlUtils;

import java.util.List;

@RestController
@RequestMapping("/api/testing")
public class TestingController {
    private final TestingService testingService;
    private final String frontendUrl;

    public TestingController(
            TestingService testingService,
            @Value("${app.frontend.url:http://localhost:3000}") String frontendUrl) {
        this.testingService = testingService;
        this.frontendUrl = frontendUrl;
    }
    @PostMapping(value="/public/codetalk",produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> guestCodeTalk(@RequestBody UserChatRequest userChatRequest){
        ValidationSupport.requireValidChatRequest(userChatRequest);
        return ResponseEntity.ok(testingService.guestUserResponseFromCode(userChatRequest));
    }

    @GetMapping("/home")
    public String Home(@AuthenticationPrincipal OidcUser oidcUser){
        String subject = requireSubject(oidcUser);
        String name = oidcUser.getFullName() != null ? oidcUser.getFullName() : subject;
        return "Welcome Home " + name;
    }

    @GetMapping(value = "/auth/callback", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> authCallback(@AuthenticationPrincipal OidcUser oidcUser) {
        String safeName = HtmlUtils.htmlEscape(oidcUser != null && oidcUser.getFullName() != null
                ? oidcUser.getFullName()
                : "User");
        String safeTarget = (frontendUrl.startsWith("http://") || frontendUrl.startsWith("https://")
                ? frontendUrl
                : "http://localhost:3000")
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("<", "\\u003c");
        String html = """
                <!doctype html>
                <html lang="en">
                <head><meta charset="utf-8"><title>Signed In · Cester</title></head>
                <body style="background:#000;color:#fff;font-family:sans-serif;display:grid;place-items:center;min-height:100vh;margin:0">
                  <div style="text-align:center">
                    <p>Welcome Home %s</p>
                    <p style="color:#999;font-size:13px">Returning to Cester Workbench...</p>
                  </div>
                  <script>
                    (function () {
                      var frontendUrl = "%s";
                      try {
                        if (window.opener && !window.opener.closed) {
                          window.opener.postMessage({ type: "cester-auth-success" }, "*");
                          window.close();
                          return;
                        }
                      } catch (e) {}
                      window.location.replace(frontendUrl);
                    })();
                  </script>
                </body>
                </html>
                """.formatted(safeName, safeTarget);
        return ResponseEntity.ok(html);
    }

    @PostMapping(value = "/code/Codetalk", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> CodeTalkingModel(
            @RequestBody UserChatRequest userChatRequest, @AuthenticationPrincipal OidcUser oidcUser) {
        String subject = requireSubject(oidcUser);
        ValidationSupport.requireValidChatRequest(userChatRequest);
        StreamingResponseBody res = testingService.getUserResponseFromCode(userChatRequest, subject);
        return ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM).body(res);
    }

    @GetMapping(value = "/code/talk", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> TalkingModel(
            @RequestParam("input") String codes,
            @AuthenticationPrincipal OidcUser oidcUser) {
        String subject = requireSubject(oidcUser);
        ValidationSupport.requireNonBlank(codes, "input");
        StreamingResponseBody res = testingService.getUserResponse(codes, subject);
        return ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM).body(res);
    }

    @GetMapping("/audit/activities")
    public ResponseEntity<List<UserActivityDTO>> getUserActivities(@AuthenticationPrincipal OidcUser oidcUser) {
        return ResponseEntity.ok(testingService.getUserActivities(requireSubject(oidcUser)));
    }

    @GetMapping("/audit/chat-history")
    public ResponseEntity<List<UserChatHistoryDTO>> getUserChatHistory(@AuthenticationPrincipal OidcUser oidcUser) {
        return ResponseEntity.ok(testingService.getUserChatHistory(requireSubject(oidcUser)));
    }

    @GetMapping("/audit/summary")
    public ResponseEntity<UserAuditSummaryDTO> getUserAuditSummary(@AuthenticationPrincipal OidcUser oidcUser) {
        return ResponseEntity.ok(testingService.getUserAuditSummary(requireSubject(oidcUser)));
    }

    private static String requireSubject(OidcUser oidcUser) {
        if (oidcUser == null || oidcUser.getSubject() == null || oidcUser.getSubject().isBlank()) {
            throw new UnauthorizedException("Authentication required");
        }
        return oidcUser.getSubject();
    }
}
