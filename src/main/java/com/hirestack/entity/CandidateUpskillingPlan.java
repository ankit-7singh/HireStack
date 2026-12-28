package com.hirestack.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "candidate_upskilling_plans")
public class CandidateUpskillingPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false, unique = true)
    private Long applicationId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "rejection_count", nullable = false)
    private Integer rejectionCount = 1;

    @Column(name = "rejected_at", nullable = false)
    private LocalDateTime rejectedAt;

    @Column(name = "cooldown_until")
    private LocalDateTime cooldownUntil;

    @Column(name = "ai_feedback", columnDefinition = "TEXT")
    private String aiFeedback;

    @Column(name = "roadmap_text", columnDefinition = "TEXT")
    private String roadmapText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "youtube_links_json", columnDefinition = "json")
    private String youtubeLinksJson = "[]";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "certifications_json", columnDefinition = "json")
    private String certificationsJson = "[]";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (rejectedAt == null) rejectedAt = now;
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Integer getRejectionCount() { return rejectionCount; }
    public void setRejectionCount(Integer rejectionCount) { this.rejectionCount = rejectionCount; }
    public LocalDateTime getRejectedAt() { return rejectedAt; }
    public void setRejectedAt(LocalDateTime rejectedAt) { this.rejectedAt = rejectedAt; }
    public LocalDateTime getCooldownUntil() { return cooldownUntil; }
    public void setCooldownUntil(LocalDateTime cooldownUntil) { this.cooldownUntil = cooldownUntil; }
    public String getAiFeedback() { return aiFeedback; }
    public void setAiFeedback(String aiFeedback) { this.aiFeedback = aiFeedback; }
    public String getRoadmapText() { return roadmapText; }
    public void setRoadmapText(String roadmapText) { this.roadmapText = roadmapText; }
    public String getYoutubeLinksJson() { return youtubeLinksJson; }
    public void setYoutubeLinksJson(String youtubeLinksJson) { this.youtubeLinksJson = youtubeLinksJson; }
    public String getCertificationsJson() { return certificationsJson; }
    public void setCertificationsJson(String certificationsJson) { this.certificationsJson = certificationsJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}