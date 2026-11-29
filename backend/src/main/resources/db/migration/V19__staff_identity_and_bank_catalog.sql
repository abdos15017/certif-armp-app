ALTER TABLE users
    ADD COLUMN expert_nni VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD CONSTRAINT ck_users_expert_nni CHECK (
        expert_nni IS NULL OR (role = 'EXPERT' AND REGEXP_LIKE(expert_nni, '^[0-9]{10}$', 'c'))
    );

ALTER TABLE question_categories
    ADD COLUMN description_fr VARCHAR(2000) NULL,
    ADD COLUMN description_ar VARCHAR(2000) NULL,
    ADD COLUMN created_at DATETIME(6) NULL;
