ALTER TABLE test_certificates
 ADD COLUMN holder_nni VARCHAR(10) NULL,
 ADD COLUMN holder_birth_date DATE NULL,
 ADD COLUMN holder_birth_place VARCHAR(200) NULL;
