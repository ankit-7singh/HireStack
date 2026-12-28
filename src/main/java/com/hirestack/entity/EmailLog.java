package com.hirestack.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "email_logs")
public class EmailLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(name = "template_code", nullable = false)
    String templateCode;
    @Column(name = "recipient_email", nullable = false)
    String recipientEmail;
    @Column(nullable = false)
    String subject;
    @Column(nullable = false)
    String status;
    @Column(columnDefinition = "TEXT")
    String errorMessage;
    LocalDateTime sentAt;

    @PrePersist
    void p() {
        sentAt = LocalDateTime.now();
    }

    public void setTemplateCode(String v) {
        templateCode = v;
    }

    public void setRecipientEmail(String v) {
        recipientEmail = v;
    }

    public void setSubject(String v) {
        subject = v;
    }

    public void setStatus(String v) {
        status = v;
    }

    public void setErrorMessage(String v) {
        errorMessage = v;
    }
}
