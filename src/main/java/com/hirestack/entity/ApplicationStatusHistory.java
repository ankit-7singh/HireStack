package com.hirestack.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "application_status_history")
public class ApplicationStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(name = "application_id", nullable = false)
    Long applicationId;
    @Column(name = "from_status")
    String fromStatus;
    @Column(name = "to_status", nullable = false)
    String toStatus;
    @Column(name = "changed_by", nullable = false)
    Long changedBy;
    @Column(columnDefinition = "TEXT")
    String note;
    LocalDateTime changedAt;

    @PrePersist
    void p() {
        changedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(Long v) {
        applicationId = v;
    }

    public String getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(String v) {
        fromStatus = v;
    }

    public String getToStatus() {
        return toStatus;
    }

    public void setToStatus(String v) {
        toStatus = v;
    }

    public Long getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(Long v) {
        changedBy = v;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String v) {
        note = v;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
