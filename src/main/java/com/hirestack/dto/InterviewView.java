package com.hirestack.dto;

import java.time.LocalDateTime;

public record InterviewView(
        Long id,
        LocalDateTime scheduledAt,
        String mode,
        String locationOrLink,
        String notes
) {}
