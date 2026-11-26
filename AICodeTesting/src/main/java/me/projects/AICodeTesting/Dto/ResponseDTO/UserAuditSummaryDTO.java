package me.projects.AICodeTesting.Dto.ResponseDTO;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserAuditSummaryDTO {
    private String userId;
    private BigDecimal tokenLeft;
    private BigDecimal totalTokensUsed;
    private long totalActivities;
    private LocalDateTime lastActivityAt;
}
