CREATE TABLE question_import_batches (
    id BINARY(16) PRIMARY KEY,
    expert_id BINARY(16) NOT NULL,
    file_digest CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    report JSON NULL,
    CONSTRAINT uq_question_import_file UNIQUE (expert_id, file_digest),
    CONSTRAINT fk_question_import_expert FOREIGN KEY (expert_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE question_import_gate (
    id TINYINT PRIMARY KEY
) ENGINE=InnoDB;

INSERT INTO question_import_gate (id) VALUES (1);
