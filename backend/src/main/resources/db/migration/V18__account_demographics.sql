ALTER TABLE users
    ADD COLUMN birth_date DATE NULL,
    ADD COLUMN birth_place VARCHAR(200) NULL,
    ADD COLUMN gender VARCHAR(6) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD CONSTRAINT ck_users_gender CHECK (gender IN ('FEMALE', 'MALE', 'OTHER'));
