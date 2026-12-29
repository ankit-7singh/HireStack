package com.hirestack.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "application_attempts", uniqueConstraints =
        @UniqueConstraint(columnNames = {"application_id", "attempt_number"}))
public class ApplicationAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @Column(nullable = false)
    private String status;

    @Column(name = "ats_score")
    private BigDecimal atsScore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ats_matched_skills", columnDefinition = "json")
    private String atsMatchedSkills;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ats_missing_skills", columnDefinition = "json")
    private String atsMissingSkills;

    @Column(name = "cv_filename")
    private String cvFilename;

    @Column(name = "applied_at", nullable = false)
    private LocalDateTime appliedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "recruiter_remarks", columnDefinition = "TEXT")
    private String recruiterRemarks;

    @Column(name = "cooldown_until")
    private LocalDateTime cooldownUntil;

    public Long getId() { return id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long value) { applicationId = value; }
    public Integer getAttemptNumber() { return attemptNumber; }
    public void setAttemptNumber(Integer value) { attemptNumber = value; }
    public String getStatus() { return status; }
    public void setStatus(String value) { status = value; }
    public BigDecimal getAtsScore() { return atsScore; }
    public void setAtsScore(BigDecimal value) { atsScore = value; }
    public String getAtsMatchedSkills() { return atsMatchedSkills; }
    public void setAtsMatchedSkills(String value) { atsMatchedSkills = value; }
    public String getAtsMissingSkills() { return atsMissingSkills; }
    public void setAtsMissingSkills(String value) { atsMissingSkills = value; }
    public String getCvFilename() { return cvFilename; }
    public void setCvFilename(String value) { cvFilename = value; }
    public LocalDateTime getAppliedAt() { return appliedAt; }
    public void setAppliedAt(LocalDateTime value) { appliedAt = value; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime value) { updatedAt = value; }
    public String getRecruiterRemarks() { return recruiterRemarks; }
    public void setRecruiterRemarks(String value) { recruiterRemarks = value; }
    public LocalDateTime getCooldownUntil() { return cooldownUntil; }
    public void setCooldownUntil(LocalDateTime value) { cooldownUntil = value; }
}
