package me.projects.AICodeTesting.Exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Thrown when a client exceeds the Redis-backed per-endpoint rate limit.
 */
@Getter
public class RateLimitExceededException extends BaseAppException {
    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        super(
                HttpStatus.TOO_MANY_REQUESTS,
                "RATE_LIMIT_EXCEEDED",
                "Rate limit exceeded. Try again after " + retryAfterSeconds + " seconds."
        );
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
