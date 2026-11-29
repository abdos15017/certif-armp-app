ALTER TABLE exam_sessions
    ADD COLUMN started_at DATETIME(6) NULL,
    ADD COLUMN expires_at DATETIME(6) NULL,
    ADD COLUMN started_by BINARY(16) NULL,
    ADD COLUMN incident_detail VARCHAR(500) NULL,
    ADD FOREIGN KEY (started_by) REFERENCES users (id);

ALTER TABLE session_enrollments
    ADD COLUMN ready_language CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN ready_generation CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN ready_at DATETIME(6) NULL,
    ADD COLUMN admission VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN decided_by BINARY(16) NULL,
    ADD COLUMN decided_at DATETIME(6) NULL,
    ADD FOREIGN KEY (decided_by) REFERENCES users (id),
    ADD CONSTRAINT ck_enrollment_language CHECK (ready_language IN ('FR', 'AR')),
    ADD CONSTRAINT ck_enrollment_admission CHECK (admission IN ('ADMITTED', 'REFUSED', 'RESCHEDULE_REQUIRED'));

CREATE TABLE exam_attempts (
    id BINARY(16) PRIMARY KEY,
    session_id BINARY(16) NOT NULL,
    candidate_id BINARY(16) NOT NULL,
    language CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    opened_at DATETIME(6) NOT NULL,
    status VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'IN_PROGRESS',
    cancelled_at DATETIME(6) NULL,
    UNIQUE (session_id, candidate_id),
    UNIQUE (id, session_id),
    FOREIGN KEY (session_id, candidate_id) REFERENCES session_enrollments (session_id, candidate_id),
    CONSTRAINT ck_attempt_language CHECK (language IN ('FR', 'AR')),
    CONSTRAINT ck_attempt_state CHECK (status IN ('IN_PROGRESS', 'CANCELLED')),
    CONSTRAINT ck_attempt_cancelled CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL))
) ENGINE=InnoDB;

CREATE TABLE attempt_questions (
    attempt_id BINARY(16) NOT NULL,
    session_id BINARY(16) NOT NULL,
    question_version_id BINARY(16) NOT NULL,
    position_no INT NOT NULL,
    option_order CHAR(4) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (attempt_id, position_no),
    UNIQUE (attempt_id, question_version_id),
    FOREIGN KEY (attempt_id, session_id) REFERENCES exam_attempts (id, session_id),
    FOREIGN KEY (session_id, question_version_id) REFERENCES session_questions (session_id, question_version_id),
    CONSTRAINT ck_attempt_position CHECK (position_no > 0),
    CONSTRAINT ck_attempt_options CHECK (
        REGEXP_LIKE(option_order, '^[A-D]{4}$', 'c')
        AND LOCATE('A', option_order) > 0 AND LOCATE('B', option_order) > 0
        AND LOCATE('C', option_order) > 0 AND LOCATE('D', option_order) > 0
    )
) ENGINE=InnoDB;
