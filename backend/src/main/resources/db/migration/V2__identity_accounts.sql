CREATE TABLE users (
    id BINARY(16) PRIMARY KEY,
    role VARCHAR(9) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    staff_username VARCHAR(100) NULL,
    nni VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NULL,
    username VARCHAR(100) GENERATED ALWAYS AS (COALESCE(nni, staff_username)) VIRTUAL,
    password_hash VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    phone VARCHAR(8) CHARACTER SET ascii COLLATE ascii_bin NULL,
    status VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ACTIVE',
    failed_attempts TINYINT UNSIGNED NOT NULL DEFAULT 0,
    locked_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    admin_slot TINYINT GENERATED ALWAYS AS (CASE WHEN role = 'ADMIN' THEN 1 END) VIRTUAL,
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_admin UNIQUE (admin_slot),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'MANAGER', 'EXPERT', 'CANDIDATE')),
    CONSTRAINT ck_users_username CHECK (
        (role = 'CANDIDATE' AND staff_username IS NULL AND nni IS NOT NULL
            AND CHAR_LENGTH(nni) = 10 AND REGEXP_LIKE(nni, '^[0-9]{10}$', 'c'))
        OR (role <> 'CANDIDATE' AND nni IS NULL AND staff_username IS NOT NULL
            AND CHAR_LENGTH(TRIM(staff_username)) > 0
            AND NOT (CHAR_LENGTH(staff_username) = 10 AND REGEXP_LIKE(staff_username, '^[0-9]{10}$', 'c')))
    ),
    CONSTRAINT ck_users_phone CHECK (
        phone IS NULL OR (CHAR_LENGTH(phone) = 8 AND REGEXP_LIKE(phone, '^[2347][0-9]{7}$', 'c'))
    ),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'LOCKED', 'DISABLED', 'DISABLED_AFTER_EXAM')),
    CONSTRAINT ck_users_failed_attempts CHECK (failed_attempts <= 5),
    CONSTRAINT ck_users_lock_timestamp CHECK ((status = 'LOCKED') = (locked_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;
