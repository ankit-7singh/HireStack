CREATE TABLE cv_file_data (
    cv_id BIGINT PRIMARY KEY,
    file_data MEDIUMBLOB NOT NULL,
    CONSTRAINT fk_cv_file_data_cv FOREIGN KEY (cv_id) REFERENCES cvs(id) ON DELETE CASCADE
);
