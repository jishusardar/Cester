package me.projects.AICodeTesting.Exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base runtime exception carrying an HTTP status and machine-readable error code.
 */
@Getter
public abstract class BaseAppException extends RuntimeException {
    private final HttpStatus status;
    private final String errorCode;

    protected BaseAppException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    protected BaseAppException(HttpStatus status, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
    }
}
