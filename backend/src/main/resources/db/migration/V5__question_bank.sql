CREATE TABLE question_categories (
    id BINARY(16) PRIMARY KEY,
    code VARCHAR(100) NOT NULL UNIQUE,
    name_fr VARCHAR(200) NOT NULL,
    name_ar VARCHAR(200) NOT NULL,
    archived_at DATETIME(6) NULL,
    CONSTRAINT ck_category_labels CHECK (
        REGEXP_LIKE(name_fr, '[^[:space:]]') AND REGEXP_LIKE(name_ar, '[^[:space:]]')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE questions (
    id BINARY(16) PRIMARY KEY,
    external_code VARCHAR(100) NOT NULL UNIQUE,
    created_by BINARY(16) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_question_author FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE question_versions (
    id BINARY(16) PRIMARY KEY,
    question_id BINARY(16) NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    category_id BINARY(16) NOT NULL,
    level VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    prompt_fr TEXT NOT NULL,
    prompt_ar TEXT NOT NULL,
    option_a_fr TEXT NOT NULL,
    option_a_ar TEXT NOT NULL,
    option_b_fr TEXT NOT NULL,
    option_b_ar TEXT NOT NULL,
    option_c_fr TEXT NOT NULL,
    option_c_ar TEXT NOT NULL,
    option_d_fr TEXT NOT NULL,
    option_d_ar TEXT NOT NULL,
    correct_code CHAR(1) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    regulatory_reference VARCHAR(500) NULL,
    status VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'DRAFT',
    created_by BINARY(16) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    approved_by BINARY(16) NULL,
    approved_at DATETIME(6) NULL,
    CONSTRAINT uq_question_version UNIQUE (question_id, version_no),
    CONSTRAINT fk_version_question FOREIGN KEY (question_id) REFERENCES questions (id),
    CONSTRAINT fk_version_category FOREIGN KEY (category_id) REFERENCES question_categories (id),
    CONSTRAINT fk_version_author FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_version_approver FOREIGN KEY (approved_by) REFERENCES users (id),
    CONSTRAINT ck_version_number CHECK (version_no > 0),
    CONSTRAINT ck_version_level CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT ck_version_correct_code CHECK (correct_code IN ('A', 'B', 'C', 'D')),
    CONSTRAINT ck_version_text CHECK (
        REGEXP_LIKE(prompt_fr, '[^[:space:]]')
        AND REGEXP_LIKE(prompt_ar, '[^[:space:]]')
        AND REGEXP_LIKE(option_a_fr, '[^[:space:]]')
        AND REGEXP_LIKE(option_a_ar, '[^[:space:]]')
        AND REGEXP_LIKE(option_b_fr, '[^[:space:]]')
        AND REGEXP_LIKE(option_b_ar, '[^[:space:]]')
        AND REGEXP_LIKE(option_c_fr, '[^[:space:]]')
        AND REGEXP_LIKE(option_c_ar, '[^[:space:]]')
        AND REGEXP_LIKE(option_d_fr, '[^[:space:]]')
        AND REGEXP_LIKE(option_d_ar, '[^[:space:]]')
    ),
    CONSTRAINT ck_version_status CHECK (
        status IN ('DRAFT', 'PENDING_MANAGER_APPROVAL', 'REJECTED', 'APPROVED', 'ARCHIVED')
    ),
    CONSTRAINT ck_version_approval CHECK (
        (status IN ('APPROVED', 'ARCHIVED') AND approved_by IS NOT NULL AND approved_at IS NOT NULL)
        OR (status NOT IN ('APPROVED', 'ARCHIVED') AND approved_by IS NULL AND approved_at IS NULL)
    ),
    INDEX ix_version_eligibility (level, status, category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

DELIMITER //
CREATE TRIGGER preserve_published_question_version
BEFORE UPDATE ON question_versions
FOR EACH ROW
BEGIN
    IF OLD.status IN ('APPROVED', 'ARCHIVED') AND (
        NEW.status NOT IN (OLD.status, 'ARCHIVED')
        OR NOT (
            (NEW.id <=> OLD.id)
            AND (NEW.question_id <=> OLD.question_id)
            AND (NEW.version_no <=> OLD.version_no)
            AND (NEW.category_id <=> OLD.category_id)
            AND (NEW.level <=> OLD.level)
            AND (CAST(NEW.prompt_fr AS BINARY) <=> CAST(OLD.prompt_fr AS BINARY))
            AND (CAST(NEW.prompt_ar AS BINARY) <=> CAST(OLD.prompt_ar AS BINARY))
            AND (CAST(NEW.option_a_fr AS BINARY) <=> CAST(OLD.option_a_fr AS BINARY))
            AND (CAST(NEW.option_a_ar AS BINARY) <=> CAST(OLD.option_a_ar AS BINARY))
            AND (CAST(NEW.option_b_fr AS BINARY) <=> CAST(OLD.option_b_fr AS BINARY))
            AND (CAST(NEW.option_b_ar AS BINARY) <=> CAST(OLD.option_b_ar AS BINARY))
            AND (CAST(NEW.option_c_fr AS BINARY) <=> CAST(OLD.option_c_fr AS BINARY))
            AND (CAST(NEW.option_c_ar AS BINARY) <=> CAST(OLD.option_c_ar AS BINARY))
            AND (CAST(NEW.option_d_fr AS BINARY) <=> CAST(OLD.option_d_fr AS BINARY))
            AND (CAST(NEW.option_d_ar AS BINARY) <=> CAST(OLD.option_d_ar AS BINARY))
            AND (NEW.correct_code <=> OLD.correct_code)
            AND (CAST(NEW.regulatory_reference AS BINARY) <=> CAST(OLD.regulatory_reference AS BINARY))
            AND (NEW.created_by <=> OLD.created_by)
            AND (NEW.created_at <=> OLD.created_at)
            AND (NEW.approved_by <=> OLD.approved_by)
            AND (NEW.approved_at <=> OLD.approved_at)
        )
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Published question versions are immutable';
    END IF;
END//

CREATE TRIGGER preserve_question_version_history
BEFORE DELETE ON question_versions
FOR EACH ROW
BEGIN
    IF OLD.status IN ('APPROVED', 'ARCHIVED') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Published question versions cannot be deleted';
    END IF;
END//
DELIMITER ;
