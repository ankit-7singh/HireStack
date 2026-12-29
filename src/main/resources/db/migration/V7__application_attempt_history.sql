CREATE TABLE application_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    attempt_number INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    ats_score DECIMAL(5,2),
    ats_matched_skills JSON,
    ats_missing_skills JSON,
    cv_filename VARCHAR(255),
    applied_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    recruiter_remarks TEXT,
    cooldown_until DATETIME(6),
    UNIQUE(application_id, attempt_number),
    CONSTRAINT fk_attempt_application FOREIGN KEY(application_id) REFERENCES applications(id) ON DELETE CASCADE
);
