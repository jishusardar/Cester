package me.projects.audit.Service;

import lombok.RequiredArgsConstructor;
import me.projects.audit.DTO.UserActivityResponseDTO;
import me.projects.audit.DTO.UserAuditEventDTO;
import me.projects.audit.DTO.UserAuditSummaryDTO;
import me.projects.audit.DTO.UserChatHistoryItemDTO;
import me.projects.audit.Entity.UserActivity;
import me.projects.audit.Repository.UserActivityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Coordinates persistence and querying of user audit activities, token balances, and chat history.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final String GENERIC_CREDIT_ACTIVITY = "CREDIT_DEDUCTION";
    private static final String DEFAULT_ACTIVITY = "UNKNOWN";

    private final UserActivityRepository userActivityRepository;

    /**
     * Records a new activity or merges partial updates sharing the same activityId
     * (e.g., chat payload from AiModel and remaining credit balance from Usermanagement).
     */
    @Transactional
    public UserActivityResponseDTO recordOrMergeActivity(UserAuditEventDTO event) {
        if (event == null || !StringUtils.hasText(event.getUserId())) {
            throw new IllegalArgumentException("userId must not be blank");
        }

        String activityId = StringUtils.hasText(event.getActivityId())
                ? event.getActivityId()
                : UUID.randomUUID().toString();

        UserActivity activity = userActivityRepository.findByActivityId(activityId)
                .orElseGet(() -> {
                    UserActivity created = new UserActivity();
                    created.setActivityId(activityId);
                    created.setUserId(event.getUserId());
                    created.setActivityType(DEFAULT_ACTIVITY);
                    created.setCreatedAt(event.getTimestamp() != null ? event.getTimestamp() : LocalDateTime.now());
                    return created;
                });

        activity.setUserId(event.getUserId());
        mergeActivityType(activity, event.getActivityType());

        if (event.getTokenUsedNow() != null) {
            activity.setTokenUsedNow(event.getTokenUsedNow());
        }
        if (event.getTokenLeft() != null) {
            activity.setTokenLeft(event.getTokenLeft());
        }
        if (StringUtils.hasText(event.getUserPrompt())) {
            activity.setUserPrompt(event.getUserPrompt());
        }
        if (StringUtils.hasText(event.getCodeSnippet())) {
            activity.setCodeSnippet(event.getCodeSnippet());
        }
        if (StringUtils.hasText(event.getAiResponse())) {
            activity.setAiResponse(event.getAiResponse());
        }
        if (StringUtils.hasText(event.getUserChatHistory())) {
            activity.setUserChatHistory(event.getUserChatHistory());
        }
        activity.setUpdatedAt(LocalDateTime.now());

        UserActivity saved = userActivityRepository.save(activity);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<UserActivityResponseDTO> getUserActivities(String userId) {
        return userActivityRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserActivityResponseDTO> getAllActivities() {
        return userActivityRepository.findAllByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserChatHistoryItemDTO> getUserChatHistory(String userId) {
        return userActivityRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream()
                .filter(this::hasChatContent)
                .map(this::toChatHistoryItem)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserAuditSummaryDTO getUserSummary(String userId) {
        List<UserActivity> activities = userActivityRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId);
        BigDecimal totalTokensUsed = activities.stream()
                .map(UserActivity::getTokenUsedNow)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal tokenLeft = userActivityRepository
                .findTopByUserIdAndTokenLeftIsNotNullOrderByUpdatedAtDescIdDesc(userId)
                .map(UserActivity::getTokenLeft)
                .orElse(null);

        LocalDateTime lastActivityAt = activities.isEmpty() ? null : activities.get(0).getCreatedAt();
        return new UserAuditSummaryDTO(userId, tokenLeft, totalTokensUsed, activities.size(), lastActivityAt);
    }

    private void mergeActivityType(UserActivity activity, String incomingType) {
        if (!StringUtils.hasText(incomingType)) {
            return;
        }
        String current = activity.getActivityType();
        // Preserve specific AI chat activity types when a generic credit-deduction event arrives later.
        boolean currentIsGeneric = !StringUtils.hasText(current)
                || DEFAULT_ACTIVITY.equals(current)
                || GENERIC_CREDIT_ACTIVITY.equals(current);
        if (currentIsGeneric || !GENERIC_CREDIT_ACTIVITY.equals(incomingType)) {
            activity.setActivityType(incomingType);
        }
    }

    private boolean hasChatContent(UserActivity activity) {
        return StringUtils.hasText(activity.getUserPrompt())
                || StringUtils.hasText(activity.getCodeSnippet())
                || StringUtils.hasText(activity.getAiResponse())
                || StringUtils.hasText(activity.getUserChatHistory());
    }

    private UserActivityResponseDTO toResponse(UserActivity activity) {
        return new UserActivityResponseDTO(
                activity.getId(),
                activity.getActivityId(),
                activity.getUserId(),
                activity.getActivityType(),
                activity.getTokenUsedNow(),
                activity.getTokenLeft(),
                activity.getUserPrompt(),
                activity.getCodeSnippet(),
                activity.getAiResponse(),
                activity.getUserChatHistory(),
                activity.getCreatedAt(),
                activity.getUpdatedAt()
        );
    }

    private UserChatHistoryItemDTO toChatHistoryItem(UserActivity activity) {
        return new UserChatHistoryItemDTO(
                activity.getActivityId(),
                activity.getActivityType(),
                activity.getUserPrompt(),
                activity.getCodeSnippet(),
                activity.getAiResponse(),
                activity.getUserChatHistory(),
                activity.getTokenUsedNow(),
                activity.getTokenLeft(),
                activity.getCreatedAt()
        );
    }
}
