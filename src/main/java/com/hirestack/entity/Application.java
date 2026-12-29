//Application.java
package com.hirestack.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.*;
import java.math.BigDecimal;

@Entity
@Table(name = "applications", uniqueConstraints = @UniqueConstraint(columnNames = { "job_id", "employee_id" }))
public class Application {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(name = "job_id", nullable = false)
    Long jobId;
    @Column(name = "employee_id", nullable = false)
    Long employeeId;
    @Column(name = "cv_id")
    Long cvId;
    @Column(name = "cv_filename_snapshot")
    String cvFilenameSnapshot;
    @Column(columnDefinition = "TEXT")
    String coverLetter;
    LocalDate availableFrom;
    @Column(nullable = false)
    String status = "APPLIED";
    BigDecimal atsScore;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    String atsMatchedSkills = "[]";
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    String atsMissingSkills = "[]";
    @Column(columnDefinition = "TEXT")
    String recruiterRemarks;
    @Column(name = "cooldown_cleared_by_admin", nullable = false)
    boolean cooldownClearedByAdmin = false;
    LocalDateTime appliedAt, updatedAt;

    @PrePersist
    void p() {
        appliedAt = updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void u() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long v) {
        jobId = v;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long v) {
        employeeId = v;
    }

    public Long getCvId() {
        return cvId;
    }

    public void setCvId(Long v) {
        cvId = v;
    }

    public String getCvFilenameSnapshot() { return cvFilenameSnapshot; }
    public void setCvFilenameSnapshot(String value) { cvFilenameSnapshot = value; }

    public String getCoverLetter() {
        return coverLetter;
    }

    public void setCoverLetter(String v) {
        coverLetter = v;
    }

    public LocalDate getAvailableFrom() {
        return availableFrom;
    }

    public void setAvailableFrom(LocalDate v) {
        availableFrom = v;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String v) {
        status = v;
    }

    public BigDecimal getAtsScore() {
        return atsScore;
    }

    public void setAtsScore(BigDecimal v) {
        atsScore = v;
    }

    public String getAtsMatchedSkills() {
        return atsMatchedSkills;
    }

    public void setAtsMatchedSkills(String v) {
        atsMatchedSkills = v;
    }

    public String getAtsMissingSkills() {
        return atsMissingSkills;
    }

    public void setAtsMissingSkills(String v) {
        atsMissingSkills = v;
    }

    public String getRecruiterRemarks() {
        return recruiterRemarks;
    }

    public void setRecruiterRemarks(String v) {
        recruiterRemarks = v;
    }

    public LocalDateTime getAppliedAt() {
        return appliedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setAppliedAt(LocalDateTime value) { appliedAt = value; }
    public boolean isCooldownClearedByAdmin() { return cooldownClearedByAdmin; }
    public void setCooldownClearedByAdmin(boolean value) { cooldownClearedByAdmin = value; }
}
