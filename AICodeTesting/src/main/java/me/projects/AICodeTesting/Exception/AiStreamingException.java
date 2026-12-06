package me.projects.AICodeTesting.Exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when reading or forwarding an AI SSE response stream fails.
 */
public class AiStreamingException extends BaseAppException {
    public AiStreamingException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "AI_STREAM_ERROR", message, cause);
    }
}
