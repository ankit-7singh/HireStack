package com.hirestack.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ApplicationHistoryView(
        Long id,
        Long jobId,
        String jobTitle,
        String status,
        BigDecimal atsScore,
        LocalDateTime appliedAt,
        List<ApplicationAttemptView> previousAttempts,
        List<ApplicationStatusHistoryView> statusHistory) {
}
