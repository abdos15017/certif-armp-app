ALTER TABLE exam_sessions ADD INDEX ix_sessions_report_window (scheduled_at, id);
