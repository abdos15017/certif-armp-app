ALTER TABLE exam_sessions
    ADD COLUMN open_ended BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN individual_draw BOOLEAN NOT NULL DEFAULT FALSE,
    MODIFY scheduled_end_at DATETIME(6) NULL;
ALTER TABLE exam_attempts ADD COLUMN expires_at DATETIME(6) NULL;
UPDATE exam_attempts a JOIN exam_sessions s ON s.id=a.session_id SET a.expires_at=s.expires_at;
CREATE TABLE enrollment_questions (
    session_id BINARY(16) NOT NULL,
    candidate_id BINARY(16) NOT NULL,
    question_version_id BINARY(16) NOT NULL,
    PRIMARY KEY(session_id,candidate_id,question_version_id),
    FOREIGN KEY(session_id,candidate_id) REFERENCES session_enrollments(session_id,candidate_id),
    FOREIGN KEY(session_id,question_version_id) REFERENCES session_questions(session_id,question_version_id)
) ENGINE=InnoDB;
CREATE TABLE admin_notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    kind VARCHAR(40) NOT NULL,
    target_id BINARY(16) NOT NULL,
    actor_id BINARY(16) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at DATETIME(6) NULL
) ENGINE=InnoDB;
