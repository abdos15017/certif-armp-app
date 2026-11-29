ALTER TABLE test_certificates
    ADD COLUMN holder_name VARCHAR(201) NULL,
    ADD COLUMN certificate_state VARCHAR(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ISSUED',
    ADD CONSTRAINT ck_test_certificate_state CHECK (certificate_state IN ('ISSUED', 'REVOKED'));

CREATE TABLE test_certificate_requests (
    id BINARY(16) PRIMARY KEY,
    attempt_id BINARY(16) NOT NULL,
    action VARCHAR(9) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reason VARCHAR(500) NOT NULL,
    requested_by BINARY(16) NOT NULL,
    requested_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    status VARCHAR(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'PENDING',
    decided_by BINARY(16) NULL,
    decided_at DATETIME(6) NULL,
    decision_reason VARCHAR(500) NULL,
    pending_attempt_id BINARY(16) GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN attempt_id END) VIRTUAL,
    UNIQUE (pending_attempt_id),
    FOREIGN KEY (attempt_id) REFERENCES test_certificates (attempt_id),
    FOREIGN KEY (requested_by) REFERENCES users (id),
    FOREIGN KEY (decided_by) REFERENCES users (id),
    CONSTRAINT ck_test_certificate_request_action CHECK (action IN ('REVOKE', 'REINSTATE')),
    CONSTRAINT ck_test_certificate_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_test_certificate_request_decision CHECK (
        (status = 'PENDING' AND decided_by IS NULL AND decided_at IS NULL AND decision_reason IS NULL)
        OR (status <> 'PENDING' AND decided_by IS NOT NULL AND decided_at IS NOT NULL AND decision_reason IS NOT NULL)
    ),
    INDEX ix_test_certificate_requests_queue (status, requested_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
