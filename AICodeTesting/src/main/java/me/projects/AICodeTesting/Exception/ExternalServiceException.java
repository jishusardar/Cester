package me.projects.AICodeTesting.Exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Thrown when an upstream microservice or infrastructure dependency fails or returns an error.
 */
@Getter
public class ExternalServiceException extends BaseAppException {
    private final String serviceName;

    public ExternalServiceException(String serviceName, HttpStatus status, String message) {
        super(status, "EXTERNAL_SERVICE_ERROR", message);
        this.serviceName = serviceName;
    }

    public ExternalServiceException(String serviceName, HttpStatus status, String message, Throwable cause) {
        super(status, "EXTERNAL_SERVICE_ERROR", message, cause);
        this.serviceName = serviceName;
    }
}
