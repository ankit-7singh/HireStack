package com.hirestack.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ApplicationAttemptView(
        Integer attemptNumber,
        String status,
        BigDecimal atsScore,
        String atsMatchedSkills,
        String atsMissingSkills,
        String cvFilename,
        LocalDateTime appliedAt,
        LocalDateTime updatedAt,
        String recruiterRemarks,
        LocalDateTime cooldownUntil) {
}
