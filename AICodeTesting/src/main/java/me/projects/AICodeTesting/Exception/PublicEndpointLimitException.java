package me.projects.AICodeTesting.Exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an unauthenticated guest client exceeds the allowed public endpoint quota.
 */
public class PublicEndpointLimitException extends BaseAppException {
    public PublicEndpointLimitException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, "PUBLIC_LIMIT_REACHED", message);
    }
}
