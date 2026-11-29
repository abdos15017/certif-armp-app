CREATE TABLE test_certificate_sequences (
    issue_year SMALLINT UNSIGNED PRIMARY KEY,
    next_value INT UNSIGNED NOT NULL
) ENGINE=InnoDB;

CREATE TABLE test_certificates (
    attempt_id BINARY(16) PRIMARY KEY,
    certificate_number VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    issued_at DATETIME(6) NOT NULL,
    pdf MEDIUMBLOB NOT NULL,
    FOREIGN KEY (attempt_id) REFERENCES exam_attempts (id)
) ENGINE=InnoDB;
