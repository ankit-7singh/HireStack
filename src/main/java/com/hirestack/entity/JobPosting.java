//JobPosting.java
package com.hirestack.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "job_postings")
public class JobPosting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(name = "recruiter_id", nullable = false)
    Long recruiterId;
    @Column(nullable = false)
    String title;
    @Column(nullable = false, columnDefinition = "TEXT")
    String description;
    String department, location, employmentType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    String requiredSkillsJson = "[]";
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    String preferredSkillsJson = "[]";
    BigDecimal minExperienceYears, maxExperienceYears, salaryMin, salaryMax;
    LocalDate deadline;
    @Column(nullable = false)
    String status = "DRAFT";
    LocalDateTime createdAt, updatedAt;

    @PrePersist
    void p() {
        createdAt = updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void u() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getRecruiterId() {
        return recruiterId;
    }

    public void setRecruiterId(Long v) {
        recruiterId = v;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String v) {
        title = v;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String v) {
        description = v;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String v) {
        department = v;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String v) {
        location = v;
    }

    public String getEmploymentType() {
        return employmentType;
    }

    public void setEmploymentType(String v) {
        employmentType = v;
    }

    public String getRequiredSkillsJson() {
        return requiredSkillsJson;
    }

    public void setRequiredSkillsJson(String v) {
        requiredSkillsJson = v;
    }

    public String getPreferredSkillsJson() {
        return preferredSkillsJson;
    }

    public void setPreferredSkillsJson(String v) {
        preferredSkillsJson = v;
    }

    public BigDecimal getMinExperienceYears() {
        return minExperienceYears;
    }

    public void setMinExperienceYears(BigDecimal v) {
        minExperienceYears = v;
    }

    public BigDecimal getMaxExperienceYears() {
        return maxExperienceYears;
    }

    public void setMaxExperienceYears(BigDecimal v) {
        maxExperienceYears = v;
    }

    public BigDecimal getSalaryMin() {
        return salaryMin;
    }

    public void setSalaryMin(BigDecimal v) {
        salaryMin = v;
    }

    public BigDecimal getSalaryMax() {
        return salaryMax;
    }

    public void setSalaryMax(BigDecimal v) {
        salaryMax = v;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate v) {
        deadline = v;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String v) {
        status = v;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
