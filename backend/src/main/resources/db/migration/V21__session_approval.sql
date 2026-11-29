ALTER TABLE exam_sessions ADD approved_by BINARY(16) NULL,
 ADD approved_at DATETIME(6) NULL,
 ADD FOREIGN KEY (approved_by) REFERENCES users(id),
 ADD CONSTRAINT ck_session_approval CHECK ((approved_by IS NULL AND approved_at IS NULL) OR (approved_by IS NOT NULL AND approved_at IS NOT NULL));
