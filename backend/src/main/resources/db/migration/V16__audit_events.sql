CREATE TABLE audit_events (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    occurred_at DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    actor_id BINARY(16) NULL,
    action VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_type VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_id BINARY(16) NOT NULL,
    detail_code VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
    request_id BINARY(16) NOT NULL,
    INDEX ix_audit_events_action (action, id)
) ENGINE=InnoDB;

CREATE TRIGGER audit_events_reject_update BEFORE UPDATE ON audit_events
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Audit events are append-only';

CREATE TRIGGER audit_events_reject_delete BEFORE DELETE ON audit_events
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Audit events are append-only';
