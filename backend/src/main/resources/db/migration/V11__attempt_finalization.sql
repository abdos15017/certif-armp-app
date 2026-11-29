ALTER TABLE exam_attempts
    DROP CHECK ck_attempt_state,
    ADD COLUMN finalized_at DATETIME(6) NULL,
    ADD COLUMN finish_reason VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN correct_count INT NULL,
    ADD COLUMN question_count INT NULL,
    ADD COLUMN passed BOOLEAN NULL,
    ADD CONSTRAINT ck_attempt_state CHECK (status IN ('IN_PROGRESS', 'FINALIZED', 'CANCELLED')),
    ADD CONSTRAINT ck_attempt_finalization CHECK (
        (finalized_at IS NULL AND finish_reason IS NULL AND correct_count IS NULL AND question_count IS NULL
            AND passed IS NULL AND status <> 'FINALIZED')
        OR (finalized_at IS NOT NULL AND finish_reason IS NOT NULL AND finish_reason IN ('SUBMITTED', 'EXPIRED')
            AND correct_count IS NOT NULL AND question_count IS NOT NULL AND question_count > 0
            AND correct_count BETWEEN 0 AND question_count AND passed IS NOT NULL AND status <> 'IN_PROGRESS')
    );

ALTER TABLE session_enrollments ADD COLUMN absent_at DATETIME(6) NULL;
ALTER TABLE exam_sessions ADD INDEX ix_sessions_expiry (status, expires_at);
