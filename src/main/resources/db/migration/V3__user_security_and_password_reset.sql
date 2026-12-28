ALTER TABLE users
    DROP CHECK chk_user_status;

ALTER TABLE users
    ADD CONSTRAINT chk_user_status
    CHECK (status IN ('ACTIVE', 'DISABLED', 'DELETED'));

CREATE TABLE password_reset_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,

    CONSTRAINT fk_password_reset_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
);