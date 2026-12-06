package me.projects.AICodeTesting.Exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a user attempts an operation without sufficient credit balance.
 */
public class InsufficientCreditsException extends BaseAppException {
    public InsufficientCreditsException(String message) {
        super(HttpStatus.PAYMENT_REQUIRED, "INSUFFICIENT_CREDITS", message);
    }
}
