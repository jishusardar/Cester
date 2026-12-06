package me.projects.AICodeTesting.Exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested user or audit resource cannot be found.
 */
public class ResourceNotFoundException extends BaseAppException {
    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message);
    }
}
