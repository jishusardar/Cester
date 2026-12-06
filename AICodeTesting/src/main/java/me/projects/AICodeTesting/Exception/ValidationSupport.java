package me.projects.AICodeTesting.Exception;

import me.projects.AICodeTesting.Dto.RequestDTO.UserChatRequest;

/**
 * Shared argument and payload validation helpers that throw {@link InvalidRequestException}.
 */
public final class ValidationSupport {

    private ValidationSupport() {
    }

    public static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidRequestException(fieldName + " must not be null");
        }
        return value;
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(fieldName + " must not be blank");
        }
        return value;
    }

    public static void requireValidChatRequest(UserChatRequest request) {
        requireNonNull(request, "userChatRequest");
        boolean hasCode = request.getCode() != null && !request.getCode().isBlank();
        boolean hasInput = request.getUserInput() != null && !request.getUserInput().isBlank();
        if (!hasCode && !hasInput) {
            throw new InvalidRequestException("Either code or userInput must be provided");
        }
    }
}
