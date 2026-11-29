ALTER TABLE test_certificates
    ADD COLUMN qr_token BINARY(16) NULL,
    ADD UNIQUE (qr_token);

ALTER TABLE test_certificate_replaced_versions
    ADD COLUMN qr_token BINARY(16) NULL,
    ADD UNIQUE (qr_token);
