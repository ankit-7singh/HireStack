// ApplicationView.java
package com.hirestack.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ApplicationView(
        Long id,
        Long jobId,
        String jobTitle,
        Long employeeId,
        String employeeName,
        String employeeEmail,
        String employeePhone,
        Long cvId,
        String cvFilename,
        String coverLetter,
        LocalDate availableFrom,
        String status,
        BigDecimal atsScore,
        String atsMatchedSkills,
        String atsMissingSkills,
        String recruiterRemarks,
        LocalDateTime appliedAt,
        LocalDateTime updatedAt,
        List<InterviewView> interviews,
        Integer rejectionCount,
        LocalDateTime rejectedAt,
        LocalDateTime cooldownUntil,
        String nextEligibleAt,
        boolean inCooldown,
        boolean cooldownClearedByAdmin,
        boolean canReapply,
        String aiFeedback,
        String roadmapText,
        String youtubeLinksJson,
        String certificationsJson,
        List<ApplicationAttemptView> previousAttempts,
        List<ApplicationStatusHistoryView> statusHistory) {
}
