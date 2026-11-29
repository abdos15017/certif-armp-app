ALTER TABLE exam_sessions ADD COLUMN title VARCHAR(220) NULL;
UPDATE exam_sessions s JOIN exam_template_versions v ON v.id=s.template_version_id SET s.title=CONCAT('Session ',v.title);
ALTER TABLE exam_attempts ADD COLUMN last_seen_at DATETIME(6) NULL, ADD COLUMN network_cancelled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE admin_notifications ADD COLUMN pending_password_hash VARCHAR(255) NULL,
 ADD COLUMN decision VARCHAR(12) NULL, ADD COLUMN decided_by BINARY(16) NULL, ADD COLUMN decided_at DATETIME(6) NULL;
