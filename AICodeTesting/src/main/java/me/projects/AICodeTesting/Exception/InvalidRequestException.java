package me.projects.AICodeTesting.Exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when incoming request parameters, payloads, or method arguments are invalid or missing.
 */
public class InvalidRequestException extends BaseAppException {
    public InvalidRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }
}
