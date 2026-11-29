ALTER TABLE test_certificates
    ADD COLUMN version_no INT NOT NULL DEFAULT 1,
    ADD CONSTRAINT ck_test_certificate_version CHECK (version_no > 0);

CREATE TABLE test_certificate_replaced_versions (
    attempt_id BINARY(16) NOT NULL,
    version_no INT NOT NULL,
    holder_name VARCHAR(201) NULL,
    pdf MEDIUMBLOB NOT NULL,
    replaced_by BINARY(16) NOT NULL,
    replaced_at DATETIME(6) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    PRIMARY KEY (attempt_id, version_no),
    FOREIGN KEY (attempt_id) REFERENCES test_certificates (attempt_id),
    FOREIGN KEY (replaced_by) REFERENCES users (id),
    CONSTRAINT ck_test_certificate_replaced_version CHECK (version_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
