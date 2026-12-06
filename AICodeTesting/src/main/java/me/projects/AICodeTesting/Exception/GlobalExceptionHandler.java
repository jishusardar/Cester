package me.projects.AICodeTesting.Exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import me.projects.AICodeTesting.Service.Testing.ErrorLoggingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Translates application, validation, interceptor, and downstream client exceptions into JSON responses.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private final ErrorLoggingService errorLoggingService;

    public GlobalExceptionHandler() {
        this.errorLoggingService = null;
    }

    @Autowired
    public GlobalExceptionHandler(ErrorLoggingService errorLoggingService) {
        this.errorLoggingService = errorLoggingService;
    }

    @ExceptionHandler(BaseAppException.class)
    public ResponseEntity<ApiErrorResponse> handleBaseAppException(
            BaseAppException ex,
            HttpServletRequest request,
            HttpServletResponse response) {
        HttpHeaders headers = new HttpHeaders();
        if (ex instanceof RateLimitExceededException rateLimitEx) {
            headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(rateLimitEx.getRetryAfterSeconds()));
        }
        return buildResponse(ex.getStatus(), ex.getErrorCode(), ex.getMessage(), headers, request, response, true);
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<ApiErrorResponse> handleRestClientResponseException(
            RestClientResponseException ex,
            HttpServletRequest request,
            HttpServletResponse response) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.BAD_GATEWAY;
        }
        String message = "Downstream service returned HTTP " + ex.getStatusCode().value();
        return buildResponse(status, "EXTERNAL_SERVICE_ERROR", message, HttpHeaders.EMPTY, request, response, true);
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<ApiErrorResponse> handleRestClientException(
            RestClientException ex,
            HttpServletRequest request,
            HttpServletResponse response) {
        log.error("Downstream REST client call failed on {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.BAD_GATEWAY,
                "EXTERNAL_SERVICE_ERROR",
                "Unable to communicate with downstream service",
                HttpHeaders.EMPTY,
                request,
                response,
                true);
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiErrorResponse> handleBadRequestExceptions(
            Exception ex,
            HttpServletRequest request,
            HttpServletResponse response) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "INVALID_REQUEST",
                ex.getMessage(),
                HttpHeaders.EMPTY,
                request,
                response,
                true);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiErrorResponse> handleDataAccessException(
            DataAccessException ex,
            HttpServletRequest request,
            HttpServletResponse response) {
        log.error("Data access error on {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "DATABASE_ERROR",
                "Persistence layer is currently unavailable",
                HttpHeaders.EMPTY,
                request,
                response,
                false);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request,
            HttpServletResponse response) {
        return buildResponse(
                HttpStatus.FORBIDDEN,
                "ACCESS_DENIED",
                "You do not have permission to perform this action",
                HttpHeaders.EMPTY,
                request,
                response,
                true);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpectedException(
            Exception ex,
            HttpServletRequest request,
            HttpServletResponse response) {
        log.error("Unhandled exception on {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_SERVER_ERROR",
                "An unexpected error occurred",
                HttpHeaders.EMPTY,
                request,
                response,
                true);
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
            HttpStatus status,
            String errorCode,
            String reason,
            HttpHeaders headers,
            HttpServletRequest request,
            HttpServletResponse response,
            boolean persistError) {
        if (persistError) {
            persistErrorSafely(status, errorCode, reason, request);
        }
        if (response != null && response.isCommitted()) {
            // Cannot overwrite an already-committed SSE/streaming response with JSON.
            log.warn("Response already committed for {} ({}); suppressing JSON error body",
                    request.getRequestURI(), errorCode);
            return null;
        }
        // Clear endpoint-specific produces (e.g. text/event-stream) so JSON error serialization succeeds.
        request.removeAttribute(HandlerMapping.PRODUCIBLE_MEDIA_TYPES_ATTRIBUTE);
        ApiErrorResponse body = ApiErrorResponse.of(status.value(), errorCode, reason);
        return ResponseEntity.status(status)
                .headers(headers)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    private void persistErrorSafely(
            HttpStatus status,
            String errorCode,
            String reason,
            HttpServletRequest request) {
        if (errorLoggingService == null) {
            return;
        }
        try {
            errorLoggingService.recordError(
                    resolveAuthenticatedUserId(),
                    resolveClientIp(request),
                    request.getRequestURI(),
                    errorCode,
                    status.value(),
                    reason);
        } catch (RuntimeException ex) {
            // Never let persistence failure mask the API error response.
            log.warn("Failed to persist error log for {}: {}", request.getRequestURI(), ex.getMessage());
        }
    }

    private static String resolveAuthenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof OidcUser oidcUser) {
            String subject = oidcUser.getSubject();
            if (subject != null && !subject.isBlank()) {
                return subject;
            }
        }
        return null;
    }

    private static String resolveClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            int commaIndex = forwardedFor.indexOf(',');
            return (commaIndex > 0 ? forwardedFor.substring(0, commaIndex) : forwardedFor).trim();
        }
        return request.getRemoteAddr();
    }
}
