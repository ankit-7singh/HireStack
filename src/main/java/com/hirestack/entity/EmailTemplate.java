package com.hirestack.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "email_templates")
public class EmailTemplate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(nullable = false, unique = true)
    String code;
    @Column(nullable = false)
    String subject;
    @Column(name = "body_html", nullable = false, columnDefinition = "TEXT")
    String bodyHtml;
    LocalDateTime updatedAt;
    @Column(name = "updated_by")
    Long updatedBy;

    @PrePersist
    @PreUpdate
    void p() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String v) {
        code = v;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String v) {
        subject = v;
    }

    public String getBodyHtml() {
        return bodyHtml;
    }

    public void setBodyHtml(String v) {
        bodyHtml = v;
    }
}
