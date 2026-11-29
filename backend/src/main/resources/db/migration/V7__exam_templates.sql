CREATE TABLE exam_templates (
    id BINARY(16) PRIMARY KEY,
    code VARCHAR(100) NOT NULL UNIQUE,
    created_by BINARY(16) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE exam_template_versions (
    id BINARY(16) PRIMARY KEY,
    template_id BINARY(16) NOT NULL,
    version_no INT NOT NULL,
    title VARCHAR(200) NOT NULL,
    level VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    question_count INT NOT NULL DEFAULT 80,
    duration_minutes INT NOT NULL DEFAULT 60,
    pass_threshold DECIMAL(5,2) NOT NULL DEFAULT 75.00,
    status VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'DRAFT',
    created_by BINARY(16) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_by BINARY(16) NULL,
    reviewed_at DATETIME(6) NULL,
    activated_by BINARY(16) NULL,
    activated_at DATETIME(6) NULL,
    active_template_id BINARY(16) GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN template_id END) VIRTUAL,
    UNIQUE (template_id, version_no),
    UNIQUE (active_template_id),
    FOREIGN KEY (template_id) REFERENCES exam_templates (id),
    FOREIGN KEY (created_by) REFERENCES users (id),
    FOREIGN KEY (reviewed_by) REFERENCES users (id),
    FOREIGN KEY (activated_by) REFERENCES users (id),
    CONSTRAINT ck_template_parameters CHECK (
        version_no > 0 AND question_count > 0 AND duration_minutes > 0 AND pass_threshold BETWEEN 0 AND 100
    ),
    CONSTRAINT ck_template_level CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT ck_template_status CHECK (
        status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED', 'ACTIVE', 'SUPERSEDED')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE exam_template_categories (
    version_id BINARY(16) NOT NULL,
    category_id BINARY(16) NOT NULL,
    PRIMARY KEY (version_id, category_id),
    FOREIGN KEY (version_id) REFERENCES exam_template_versions (id),
    FOREIGN KEY (category_id) REFERENCES question_categories (id)
) ENGINE=InnoDB;
