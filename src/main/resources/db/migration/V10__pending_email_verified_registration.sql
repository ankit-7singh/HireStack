CREATE TABLE pending_registrations (
    email VARCHAR(255) NOT NULL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    country VARCHAR(80) NOT NULL,
    country_code VARCHAR(8) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    otp_hash VARCHAR(60) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    sent_at DATETIME(6) NOT NULL,
    failed_attempts INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_pending_registration_expires_at (expires_at)
);
