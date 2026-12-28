CREATE TABLE candidate_upskilling_plans (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL UNIQUE,
    employee_id BIGINT NOT NULL,
    rejection_count INT NOT NULL DEFAULT 1,
    rejected_at DATETIME(6) NOT NULL,
    cooldown_until DATETIME(6) NULL,
    ai_feedback TEXT,
    roadmap_text TEXT,
    youtube_links_json JSON,
    certifications_json JSON,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_upskill_app FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_upskill_user FOREIGN KEY (employee_id) REFERENCES users(id)
);

CREATE INDEX idx_upskill_employee_cooldown ON candidate_upskilling_plans(employee_id, cooldown_until);

INSERT IGNORE INTO system_settings (setting_key, setting_value, updated_at)
VALUES
    ('cooldown.rejection_threshold', '3', NOW(6)),
    ('cooldown.short_days', '30', NOW(6)),
    ('cooldown.long_days', '90', NOW(6)),
    ('ats.pass_threshold', '60', NOW(6));