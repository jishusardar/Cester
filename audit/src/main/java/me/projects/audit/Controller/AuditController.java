package me.projects.audit.Controller;

import lombok.RequiredArgsConstructor;
import me.projects.audit.DTO.UserActivityResponseDTO;
import me.projects.audit.DTO.UserAuditEventDTO;
import me.projects.audit.DTO.UserAuditSummaryDTO;
import me.projects.audit.DTO.UserChatHistoryItemDTO;
import me.projects.audit.Service.AuditService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    @PostMapping("/activities")
    public ResponseEntity<UserActivityResponseDTO> recordActivity(@RequestBody UserAuditEventDTO event) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auditService.recordOrMergeActivity(event));
    }

    @GetMapping("/activities")
    public ResponseEntity<List<UserActivityResponseDTO>> getAllActivities() {
        return ResponseEntity.ok(auditService.getAllActivities());
    }

    @GetMapping("/activities/user/{userId}")
    public ResponseEntity<List<UserActivityResponseDTO>> getUserActivities(@PathVariable String userId) {
        return ResponseEntity.ok(auditService.getUserActivities(userId));
    }

    @GetMapping("/activities/user/{userId}/chat-history")
    public ResponseEntity<List<UserChatHistoryItemDTO>> getUserChatHistory(@PathVariable String userId) {
        return ResponseEntity.ok(auditService.getUserChatHistory(userId));
    }

    @GetMapping("/activities/user/{userId}/summary")
    public ResponseEntity<UserAuditSummaryDTO> getUserSummary(@PathVariable String userId) {
        return ResponseEntity.ok(auditService.getUserSummary(userId));
    }
}
