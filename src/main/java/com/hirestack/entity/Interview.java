//Interview.java
package com.hirestack.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "interviews")
public class Interview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "application_id", nullable = false)
    Long applicationId;

    @Column(name = "scheduled_at", nullable = false)
    LocalDateTime scheduledAt;

    @Column(name = "mode")
    String mode;

    @Column(name = "interviewer_name")
    String interviewerName;

    @Column(name = "location_or_link")
    String locationOrLink;

    @Column(name = "location")
    String location;

    @Column(columnDefinition = "TEXT")
    String notes;

    @Column(name = "created_by", nullable = false)
    Long createdBy;

    LocalDateTime createdAt;

    @PrePersist
    void p() {
        createdAt = LocalDateTime.now();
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

    public LocalDateTime getScheduledAt() {
        return scheduledAt;
    }

    public void setScheduledAt(LocalDateTime v) {
        scheduledAt = v;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String v) {
        mode = v;
    }

    public String getInterviewerName() {
        return interviewerName;
    }

    public void setInterviewerName(String v) {
        interviewerName = v;
    }

    public String getLocationOrLink() {
        return locationOrLink;
    }

    public void setLocationOrLink(String v) {
        locationOrLink = v;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String v) {
        location = v;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String v) {
        notes = v;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long v) {
        createdBy = v;
    }
}