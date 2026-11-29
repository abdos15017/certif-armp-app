CREATE TABLE exam_sessions (
    id BINARY(16) PRIMARY KEY,
    template_version_id BINARY(16) NOT NULL,
    scheduled_at DATETIME(6) NOT NULL,
    scheduled_end_at DATETIME(6) NOT NULL,
    status VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'SCHEDULED',
    created_by BINARY(16) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    cancelled_by BINARY(16) NULL,
    cancelled_at DATETIME(6) NULL,
    cancellation_reason VARCHAR(40) NULL,
    FOREIGN KEY (template_version_id) REFERENCES exam_template_versions (id),
    FOREIGN KEY (created_by) REFERENCES users (id),
    FOREIGN KEY (cancelled_by) REFERENCES users (id),
    CONSTRAINT ck_session_interval CHECK (scheduled_end_at > scheduled_at),
    CONSTRAINT ck_session_status CHECK (status IN ('SCHEDULED', 'RUNNING', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_session_cancellation CHECK (
        (status = 'CANCELLED' AND cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND cancellation_reason IS NOT NULL)
        OR (status <> 'CANCELLED' AND cancelled_by IS NULL AND cancelled_at IS NULL AND cancellation_reason IS NULL)
    ),
    INDEX ix_sessions_template_status (template_version_id, status)
) ENGINE=InnoDB;

CREATE TABLE session_questions (
    session_id BINARY(16) NOT NULL,
    question_version_id BINARY(16) NOT NULL,
    PRIMARY KEY (session_id, question_version_id),
    FOREIGN KEY (session_id) REFERENCES exam_sessions (id),
    FOREIGN KEY (question_version_id) REFERENCES question_versions (id)
) ENGINE=InnoDB;

CREATE TABLE session_enrollments (
    session_id BINARY(16) NOT NULL,
    candidate_id BINARY(16) NOT NULL,
    PRIMARY KEY (session_id, candidate_id),
    FOREIGN KEY (session_id) REFERENCES exam_sessions (id),
    FOREIGN KEY (candidate_id) REFERENCES users (id),
    INDEX ix_session_enrollment_candidate (candidate_id, session_id)
) ENGINE=InnoDB;
