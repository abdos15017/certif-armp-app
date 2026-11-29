CREATE TABLE attempt_answers (
    attempt_id BINARY(16) NOT NULL,
    question_version_id BINARY(16) NOT NULL,
    selected_option_code CHAR(1) CHARACTER SET ascii COLLATE ascii_bin NULL,
    revision BIGINT NOT NULL,
    saved_at DATETIME(6) NOT NULL,
    PRIMARY KEY (attempt_id, question_version_id),
    FOREIGN KEY (attempt_id, question_version_id)
        REFERENCES attempt_questions (attempt_id, question_version_id),
    CONSTRAINT ck_answer_code CHECK (selected_option_code IN ('A', 'B', 'C', 'D')),
    CONSTRAINT ck_answer_revision CHECK (revision > 0)
) ENGINE=InnoDB;
