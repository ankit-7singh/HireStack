CREATE TABLE roles (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE users (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(120) NOT NULL, email VARCHAR(255) NOT NULL UNIQUE,
 password_hash VARCHAR(255) NOT NULL, country VARCHAR(80), country_code VARCHAR(8) NOT NULL,
 phone_number VARCHAR(20) NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
 last_login_at DATETIME(6), created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 CONSTRAINT chk_user_status CHECK (status IN ('ACTIVE','DISABLED'))
);
CREATE TABLE user_roles (user_id BIGINT NOT NULL, role_id BIGINT NOT NULL, PRIMARY KEY(user_id, role_id),
 CONSTRAINT fk_ur_user FOREIGN KEY(user_id) REFERENCES users(id), CONSTRAINT fk_ur_role FOREIGN KEY(role_id) REFERENCES roles(id));
CREATE TABLE employee_profiles (
 user_id BIGINT PRIMARY KEY, headline VARCHAR(255), total_experience_years DECIMAL(4,1), current_organisation VARCHAR(180),
 current_designation VARCHAR(180), previous_organisations JSON, skills_json JSON, education_json JSON, certifications_json JSON,
 preferred_location VARCHAR(180), expected_salary DECIMAL(14,2), notice_period_days INT, updated_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_profile_user FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE TABLE cvs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, employee_id BIGINT NOT NULL, version INT NOT NULL, original_filename VARCHAR(255) NOT NULL,
 stored_filename VARCHAR(255) NOT NULL UNIQUE, content_type VARCHAR(100) NOT NULL, size_bytes BIGINT NOT NULL, sha256 VARCHAR(64) NOT NULL,
 extracted_text MEDIUMTEXT, uploaded_at DATETIME(6) NOT NULL, UNIQUE(employee_id, version), CONSTRAINT fk_cv_user FOREIGN KEY(employee_id) REFERENCES users(id)
);
CREATE TABLE job_postings (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, recruiter_id BIGINT NOT NULL, title VARCHAR(180) NOT NULL, description TEXT NOT NULL,
 department VARCHAR(120), location VARCHAR(180), employment_type VARCHAR(50), required_skills_json JSON, preferred_skills_json JSON,
 min_experience_years DECIMAL(4,1), max_experience_years DECIMAL(4,1), salary_min DECIMAL(14,2), salary_max DECIMAL(14,2),
 deadline DATE, status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_job_recruiter FOREIGN KEY(recruiter_id) REFERENCES users(id), CONSTRAINT chk_job_status CHECK(status IN ('DRAFT','OPEN','CLOSED','ARCHIVED'))
);
CREATE TABLE applications (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, job_id BIGINT NOT NULL, employee_id BIGINT NOT NULL, cv_id BIGINT NOT NULL, cover_letter TEXT,
 available_from DATE, status VARCHAR(30) NOT NULL DEFAULT 'APPLIED', ats_score DECIMAL(5,2), ats_matched_skills JSON, ats_missing_skills JSON,
 recruiter_remarks TEXT, applied_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 UNIQUE(job_id, employee_id), CONSTRAINT fk_app_job FOREIGN KEY(job_id) REFERENCES job_postings(id),
 CONSTRAINT fk_app_employee FOREIGN KEY(employee_id) REFERENCES users(id), CONSTRAINT fk_app_cv FOREIGN KEY(cv_id) REFERENCES cvs(id),
 CONSTRAINT chk_app_status CHECK(status IN ('APPLIED','ATS_SCREENING','UNDER_REVIEW','SHORTLISTED','INTERVIEW','SELECTED','REJECTED','WITHDRAWN'))
);
CREATE TABLE application_status_history (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, application_id BIGINT NOT NULL, from_status VARCHAR(30), to_status VARCHAR(30) NOT NULL,
 changed_by BIGINT NOT NULL, note TEXT, changed_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_hist_app FOREIGN KEY(application_id) REFERENCES applications(id), CONSTRAINT fk_hist_user FOREIGN KEY(changed_by) REFERENCES users(id)
);
CREATE TABLE interviews (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, application_id BIGINT NOT NULL, scheduled_at DATETIME(6) NOT NULL, mode VARCHAR(40), location_or_link VARCHAR(500),
 notes TEXT, created_by BIGINT NOT NULL, created_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_interview_app FOREIGN KEY(application_id) REFERENCES applications(id), CONSTRAINT fk_interview_user FOREIGN KEY(created_by) REFERENCES users(id)
);
CREATE TABLE audit_logs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, actor_id BIGINT NULL, action VARCHAR(80) NOT NULL, entity_type VARCHAR(80), entity_id BIGINT,
 description VARCHAR(1000), ip_address VARCHAR(64), created_at DATETIME(6) NOT NULL, CONSTRAINT fk_audit_actor FOREIGN KEY(actor_id) REFERENCES users(id)
);
CREATE TABLE email_templates (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(80) NOT NULL UNIQUE, subject VARCHAR(255) NOT NULL, body_html TEXT NOT NULL, updated_at DATETIME(6) NOT NULL, updated_by BIGINT NULL, CONSTRAINT fk_template_user FOREIGN KEY(updated_by) REFERENCES users(id));
CREATE TABLE email_logs (id BIGINT AUTO_INCREMENT PRIMARY KEY, template_code VARCHAR(80) NOT NULL, recipient_email VARCHAR(255) NOT NULL, subject VARCHAR(255) NOT NULL, status VARCHAR(20) NOT NULL, error_message TEXT, sent_at DATETIME(6) NOT NULL, CONSTRAINT chk_email_status CHECK(status IN ('SENT','FAILED')));
CREATE TABLE system_settings (setting_key VARCHAR(120) PRIMARY KEY, setting_value TEXT, updated_at DATETIME(6) NOT NULL, updated_by BIGINT NULL, CONSTRAINT fk_setting_user FOREIGN KEY(updated_by) REFERENCES users(id));
INSERT INTO roles(name) VALUES ('EMPLOYEE'),('RECRUITER'),('ADMIN');
