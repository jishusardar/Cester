package me.projects.AICodeTesting.Service.Testing;

import lombok.RequiredArgsConstructor;
import me.projects.AICodeTesting.Entity.ErrorLog;
import me.projects.AICodeTesting.Entity.UserError;
import me.projects.AICodeTesting.Repository.ErrorLogRepository;
import me.projects.AICodeTesting.Repository.UserErrorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Persists user-facing errors into {@code user_errors} (latest per user) and {@code error_logs} (history).
 */
@Service
@RequiredArgsConstructor
public class ErrorLoggingService {

    private static final int MAX_USER_ID_LENGTH = 255;
    private static final int MAX_IP_LENGTH = 200;
    private static final int MAX_ENDPOINT_LENGTH = 300;
    private static final int MAX_ERROR_TYPE_LENGTH = 100;

    private final UserErrorRepository userErrorRepository;
    private final ErrorLogRepository errorLogRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordError(
            String userId,
            String ip,
            String endpoint,
            String errorType,
            int statusCode,
            String reason) {
        String safeIp = normalize(ip, "UNKNOWN", MAX_IP_LENGTH);
        String resolvedUserId = (userId == null || userId.isBlank()) ? "GUEST:" + safeIp : userId;
        String safeUserId = normalize(resolvedUserId, "GUEST:UNKNOWN", MAX_USER_ID_LENGTH);
        String safeEndpoint = normalize(endpoint, "UNKNOWN", MAX_ENDPOINT_LENGTH);
        String safeErrorType = normalize(errorType, "INTERNAL_SERVER_ERROR", MAX_ERROR_TYPE_LENGTH);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        userErrorRepository.upsertUserError(
                safeUserId,
                safeIp,
                safeEndpoint,
                safeErrorType,
                statusCode,
                reason,
                now);

        UserError userRef = userErrorRepository.getReferenceById(safeUserId);
        ErrorLog errorLog = new ErrorLog();
        errorLog.setUserError(userRef);
        errorLog.setIp(safeIp);
        errorLog.setEndpoint(safeEndpoint);
        errorLog.setErrorType(safeErrorType);
        errorLog.setStatusCode(statusCode);
        errorLog.setReason(reason);
        errorLog.setCreatedAt(now);
        errorLogRepository.save(errorLog);
    }

    private static String normalize(String value, String fallback, int maxLength) {
        String candidate = (value == null || value.isBlank()) ? fallback : value.trim();
        return candidate.length() > maxLength ? candidate.substring(0, maxLength) : candidate;
    }
}
