package com.hirestack.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "actor_id")
    Long actorId;

    @Column(nullable = false)
    String action;

    String entityType;

    Long entityId;

    @Column(length = 1000)
    String description;

    String ipAddress;

    LocalDateTime createdAt;

    @Transient
    String actorName;

    @Transient
    String actorEmail;

    @Transient
    String affectedAccountName;

    @Transient
    String affectedAccountEmail;

    @PrePersist
    void p() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public void setActorId(Long v) {
        actorId = v;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String v) {
        action = v;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String v) {
        entityType = v;
    }

    public Long getEntityId() {
        return entityId;
    }

    public void setEntityId(Long v) {
        entityId = v;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String v) {
        description = v;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String v) {
        ipAddress = v;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getActorName() {
        return actorName;
    }

    public void setActorName(String v) {
        actorName = v;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public void setActorEmail(String v) {
        actorEmail = v;
    }

    public String getAffectedAccountName() {
        return affectedAccountName;
    }

    public void setAffectedAccountName(String v) {
        affectedAccountName = v;
    }

    public String getAffectedAccountEmail() {
        return affectedAccountEmail;
    }

    public void setAffectedAccountEmail(String v) {
        affectedAccountEmail = v;
    }
}