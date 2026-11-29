CREATE TABLE certificate_signatories (
 id BINARY(16) PRIMARY KEY,
 president_name VARCHAR(200) NOT NULL,
 signature MEDIUMBLOB NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
 created_by BINARY(16) NOT NULL,
 FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB;
CREATE TABLE certificate_signatory_current (
 singleton INT PRIMARY KEY,
 signatory_id BINARY(16) NULL,
 FOREIGN KEY (signatory_id) REFERENCES certificate_signatories(id),
 CHECK (singleton=1)
) ENGINE=InnoDB;
INSERT INTO certificate_signatory_current(singleton) VALUES (1);
ALTER TABLE test_certificates ADD signatory_id BINARY(16) NULL,
 ADD FOREIGN KEY (signatory_id) REFERENCES certificate_signatories(id);
