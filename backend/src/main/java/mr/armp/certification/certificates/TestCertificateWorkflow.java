package mr.armp.certification.certificates;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class TestCertificateWorkflow {
    private static final String REQUEST_SELECT = """
            SELECT BIN_TO_UUID(r.id), c.certificate_number, r.action, r.reason, r.status,
                BIN_TO_UUID(r.requested_by), r.requested_at, BIN_TO_UUID(r.decided_by), r.decided_at, r.decision_reason
            FROM test_certificate_requests r JOIN test_certificates c ON c.attempt_id = r.attempt_id
            """;
    private final JdbcTemplate jdbc;
    private final TestCertificateQr qr;
    private final AuditLog audit;
    private final boolean enabled;
    private final CertificateSignatory signatory;

    TestCertificateWorkflow(JdbcTemplate jdbc, TestCertificateQr qr, AuditLog audit, CertificateSignatory signatory,
                            @Value("${armp.certificates.test-enabled:false}") boolean enabled) {
        this.jdbc = jdbc;
        this.signatory=signatory;
        this.qr = qr;
        this.audit = audit;
        this.enabled = enabled;
    }

    Verification verify(String number, Integer version) {
        requireEnabled();
        validateNumber(number);
        if (version != null && version < 1) throw failure(HttpStatus.BAD_REQUEST);
        return jdbc.query("""
                SELECT IF(? IS NULL OR c.version_no = ?, c.holder_name, old.holder_name),
                    v.level, DATE(c.issued_at), c.certificate_state, a.status, s.status, old.version_no
                FROM test_certificates c JOIN exam_attempts a ON a.id = c.attempt_id
                JOIN exam_sessions s ON s.id = a.session_id
                JOIN exam_template_versions v ON v.id = s.template_version_id
                LEFT JOIN test_certificate_replaced_versions old ON old.attempt_id = c.attempt_id
                    AND old.version_no = ?
                WHERE c.certificate_number = ? AND (
                    ((? IS NULL OR c.version_no = ?) AND c.holder_name IS NOT NULL)
                    OR old.holder_name IS NOT NULL
                )
                """, (row, index) -> {
            String status = !"FINALIZED".equals(row.getString(5)) || "CANCELLED".equals(row.getString(6))
                    ? "TEST_CANCELLED" : row.getObject(7) != null ? "TEST_REPLACED" : "TEST_" + row.getString(4);
            return new Verification(status.equals("TEST_ISSUED"), row.getString(1), row.getString(2),
                    row.getObject(3, LocalDate.class), status);
        }, version, version, version, number, version, version)
                .stream().findFirst().orElseThrow(() -> failure(HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Verification verifyToken(UUID token) {
        requireEnabled();
        String key = token.toString();
        var version = jdbc.query("""
                SELECT certificate_number, version_no FROM test_certificates WHERE qr_token = UUID_TO_BIN(?)
                UNION ALL
                SELECT c.certificate_number, r.version_no FROM test_certificate_replaced_versions r
                JOIN test_certificates c ON c.attempt_id = r.attempt_id WHERE r.qr_token = UUID_TO_BIN(?)
                """, (row, index) -> new VersionReference(row.getString(1), row.getInt(2)), key, key)
                .stream().findFirst().orElseThrow(() -> failure(HttpStatus.NOT_FOUND));
        return verify(version.number(), version.version());
    }

    @Transactional
    public Revision correct(String manager, String number, Integer expectedVersion, String holderName, String reason) {
        requireEnabled();
        validateNumber(number);
        validateReason(reason);
        if (expectedVersion == null || expectedVersion < 1 || holderName == null || holderName.isBlank()
                || holderName.length() > 201 || holderName.chars().anyMatch(Character::isISOControl)) {
            throw failure(HttpStatus.BAD_REQUEST);
        }
        var certificate = lockCertificate(number);
        requireIssued(certificate);
        var current = jdbc.queryForObject("""
                SELECT c.version_no, DATE(c.issued_at), v.level
                FROM test_certificates c JOIN exam_attempts a ON a.id = c.attempt_id
                JOIN exam_sessions s ON s.id = a.session_id
                JOIN exam_template_versions v ON v.id = s.template_version_id
                WHERE c.attempt_id = UUID_TO_BIN(?) FOR UPDATE OF c
                """, (row, index) -> new CurrentVersion(row.getInt(1), row.getObject(2, LocalDate.class),
                row.getString(3)), certificate.attemptId());
        if (current.number() != expectedVersion) throw failure(HttpStatus.CONFLICT);
        int next = current.number() + 1;
        String name = holderName.strip();
        UUID token = UUID.randomUUID();
        var identity=CertificateIdentity.forCertificate(jdbc,certificate.attemptId());
        byte[] pdf = TestCertificatePdf.render(number, next, name, current.level(), current.issuedDate(), qr.url(token), signatory.forAttempt(certificate.attemptId()),identity);
        jdbc.update("""
                INSERT INTO test_certificate_replaced_versions
                    (attempt_id, version_no, holder_name, pdf, replaced_by, replaced_at, reason, qr_token)
                SELECT attempt_id, version_no, holder_name, pdf, UUID_TO_BIN(?), UTC_TIMESTAMP(6), ?, qr_token
                FROM test_certificates WHERE attempt_id = UUID_TO_BIN(?)
                """, manager, reason.strip(), certificate.attemptId());
        jdbc.update("""
                UPDATE test_certificates SET holder_name = ?, pdf = ?, version_no = ?, qr_token = UUID_TO_BIN(?)
                WHERE attempt_id = UUID_TO_BIN(?)
                """, name, pdf, next, token.toString(), certificate.attemptId());
        jdbc.update("UPDATE test_certificates SET holder_nni=?,holder_birth_date=?,holder_birth_place=? WHERE attempt_id=UUID_TO_BIN(?)",identity.nni(),identity.birthDate(),identity.birthPlace(),certificate.attemptId());
        audit.append(manager, AuditLog.Action.TEST_CERTIFICATE_CORRECTED, certificate.attemptId(), null);
        return new Revision(number, next, name);
    }

    Reprint reprint(String number) {
        requireEnabled();
        validateNumber(number);
        return jdbc.query("""
                SELECT c.pdf, c.version_no FROM test_certificates c JOIN exam_attempts a ON a.id = c.attempt_id
                JOIN exam_sessions s ON s.id = a.session_id
                WHERE c.certificate_number = ? AND c.certificate_state = 'ISSUED'
                    AND a.status = 'FINALIZED' AND s.status IN ('RUNNING', 'COMPLETED')
                """, (row, index) -> new Reprint(row.getBytes(1), row.getInt(2)), number).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Request propose(String manager, String number, Action action, String reason) {
        requireEnabled();
        validateNumber(number);
        validateReason(reason);
        if (action == null) throw failure(HttpStatus.BAD_REQUEST);
        Certificate certificate = lockCertificate(number);
        requireEligible(certificate, action);
        String id = UUID.randomUUID().toString();
        try {
            jdbc.update("""
                    INSERT INTO test_certificate_requests (id, attempt_id, action, reason, requested_by)
                    VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, ?, UUID_TO_BIN(?))
                    """, id, certificate.attemptId(), action.name(), reason.strip(), manager);
        } catch (DuplicateKeyException conflict) {
            throw failure(HttpStatus.CONFLICT);
        }
        audit.append(manager, AuditLog.Action.CERTIFICATE_REQUESTED, id, AuditLog.Detail.valueOf(action.name()));
        return readRequest(id);
    }

    @Transactional
    public Request decide(String admin, String id, boolean approved, String reason) {
        requireEnabled();
        validateReason(reason);
        Request request = readRequest(id);
        Certificate certificate = lockCertificate(request.number());
        if (approved) requireEligible(certificate, Action.valueOf(request.action()));
        int changed = jdbc.update("""
                UPDATE test_certificate_requests SET status = ?, decided_by = UUID_TO_BIN(?),
                    decided_at = UTC_TIMESTAMP(6), decision_reason = ?
                WHERE id = UUID_TO_BIN(?) AND status = 'PENDING'
                """, approved ? "APPROVED" : "REJECTED", admin, reason.strip(), id);
        if (changed != 1) throw failure(HttpStatus.CONFLICT);
        if (approved) {
            jdbc.update("""
                    UPDATE test_certificates SET certificate_state = ? WHERE attempt_id = UUID_TO_BIN(?)
                    """, request.action().equals("REVOKE") ? "REVOKED" : "ISSUED", certificate.attemptId());
        }
        audit.append(admin, approved ? AuditLog.Action.CERTIFICATE_REQUEST_APPROVED
                : AuditLog.Action.CERTIFICATE_REQUEST_REJECTED, id, AuditLog.Detail.valueOf(request.action()));
        // Use a current read because the initial request lookup precedes the certificate lock.
        return jdbc.query(REQUEST_SELECT + " WHERE r.id = UUID_TO_BIN(?) FOR UPDATE OF r", this::map, id).getFirst();
    }

    List<Request> pending(int page) {
        requireEnabled();
        if (page < 0) throw failure(HttpStatus.BAD_REQUEST);
        return jdbc.query(REQUEST_SELECT + """
                 WHERE r.status = 'PENDING' ORDER BY r.requested_at, r.id LIMIT 100 OFFSET ?
                """, this::map, 100L * page);
    }

    Request read(String id) {
        requireEnabled();
        return readRequest(id);
    }

    private Request readRequest(String id) {
        return jdbc.query(REQUEST_SELECT + " WHERE r.id = UUID_TO_BIN(?)", this::map, id).stream()
                .findFirst().orElseThrow(() -> failure(HttpStatus.NOT_FOUND));
    }

    private Request map(java.sql.ResultSet row, int index) throws java.sql.SQLException {
        var decided = row.getObject(9, LocalDateTime.class);
        return new Request(row.getString(1), row.getString(2), row.getString(3), row.getString(4),
                row.getString(5), row.getString(6), row.getObject(7, LocalDateTime.class).toInstant(ZoneOffset.UTC),
                row.getString(8), decided == null ? null : decided.toInstant(ZoneOffset.UTC), row.getString(10));
    }

    private Certificate lockCertificate(String number) {
        String session = jdbc.query("""
                SELECT BIN_TO_UUID(a.session_id) FROM test_certificates c
                JOIN exam_attempts a ON a.id = c.attempt_id WHERE c.certificate_number = ?
                """, (row, index) -> row.getString(1), number).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND));
        String sessionState = jdbc.queryForObject("""
                SELECT status FROM exam_sessions WHERE id = UUID_TO_BIN(?) FOR UPDATE
                """, String.class, session);
        return jdbc.query("""
                SELECT BIN_TO_UUID(c.attempt_id), c.certificate_state, a.status
                FROM test_certificates c JOIN exam_attempts a ON a.id = c.attempt_id
                WHERE c.certificate_number = ? FOR UPDATE
                """, (row, index) -> new Certificate(row.getString(1), row.getString(2), row.getString(3),
                sessionState), number).getFirst();
    }

    private static void requireEligible(Certificate certificate, Action action) {
        String expected = action == Action.REVOKE ? "ISSUED" : "REVOKED";
        if (!expected.equals(certificate.state()) || !"FINALIZED".equals(certificate.attemptState())
                || "CANCELLED".equals(certificate.sessionState())) {
            throw failure(HttpStatus.CONFLICT);
        }
    }

    private static void requireIssued(Certificate certificate) {
        requireEligible(certificate, Action.REVOKE);
    }

    private void requireEnabled() {
        if (!enabled) throw failure(HttpStatus.NOT_FOUND);
    }

    private static void validateNumber(String number) {
        if (number == null || !number.matches("(?:TEST-ARMP-[0-9]{4}-[0-9]{6,10}|ARMP-[0-9]{4}-(?:[0-9]{4}|10000))")) {
            throw failure(HttpStatus.NOT_FOUND);
        }
    }

    private static void validateReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500) throw failure(HttpStatus.BAD_REQUEST);
    }

    private static ResponseStatusException failure(HttpStatus status) {
        return new ResponseStatusException(status);
    }

    enum Action { REVOKE, REINSTATE }
    record Verification(boolean authentic, String holderName, String level, LocalDate issuedDate, String status) {}
    record Revision(String number, int version, String holderName) {}
    record Reprint(byte[] pdf, int version) {}
    private record CurrentVersion(int number, LocalDate issuedDate, String level) {}
    private record VersionReference(String number, int version) {}
    record Request(String id, String number, String action, String reason, String status, String requestedBy,
                   java.time.Instant requestedAt, String decidedBy, java.time.Instant decidedAt, String decisionReason) {}
    private record Certificate(String attemptId, String state, String attemptState, String sessionState) {}
}
