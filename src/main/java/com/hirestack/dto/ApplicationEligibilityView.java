package com.hirestack.dto;

import java.time.LocalDateTime;

public record ApplicationEligibilityView(
        Long jobId,
        String status,
        LocalDateTime cooldownUntil,
        String nextEligibleAt,
        boolean inCooldown,
        boolean cooldownClearedByAdmin,
        boolean canReapply,
        boolean canApply) {
}
