package me.projects.AICodeTesting.Exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when authentication is missing or the authenticated principal lacks a valid subject.
 */
public class UnauthorizedException extends BaseAppException {
    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED", message);
    }
}
