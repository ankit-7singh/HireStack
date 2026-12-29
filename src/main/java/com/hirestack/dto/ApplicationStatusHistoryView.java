package com.hirestack.dto;

import java.time.LocalDateTime;

public record ApplicationStatusHistoryView(
        String fromStatus,
        String toStatus,
        String note,
        LocalDateTime changedAt) {
}
