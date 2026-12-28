package com.hirestack.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record InterviewRequest(
        @NotNull Long applicationId,
        @NotNull LocalDateTime scheduledAt,
        String mode,
        String interviewerName,
        String meetingLink,
        String location,
        String notes
) {
}