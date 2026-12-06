package me.projects.AICodeTesting.Exception;

import java.time.Instant;

/**
 * Standard error payload returned by {@link GlobalExceptionHandler} for failed API requests.
 */
public record ApiErrorResponse(
        int status,
        String error,
        String reason,
        Instant timestamp
) {
    public static ApiErrorResponse of(int status, String error, String reason) {
        return new ApiErrorResponse(status, error, reason, Instant.now());
    }
}
