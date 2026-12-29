ALTER TABLE applications
    ADD COLUMN cooldown_cleared_by_admin BOOLEAN NOT NULL DEFAULT FALSE;
