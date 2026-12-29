ALTER TABLE applications
    MODIFY COLUMN cv_id BIGINT NULL,
    ADD COLUMN cv_filename_snapshot VARCHAR(255) NULL;

UPDATE applications a
JOIN cvs c ON c.id = a.cv_id
SET a.cv_filename_snapshot = c.original_filename
WHERE a.cv_filename_snapshot IS NULL;
