package mr.armp.certification.certificates;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TestCertificates {
    private final JdbcTemplate jdbc;
    private final TestCertificateQr qr;
    private final AuditLog audit;
    private final boolean enabled;
    private final CertificateSignatory signatory;

    public TestCertificates(JdbcTemplate jdbc, TestCertificateQr qr, AuditLog audit, CertificateSignatory signatory,
                            @Value("${armp.certificates.test-enabled:false}") boolean enabled) {
        this.jdbc = jdbc;
        this.signatory=signatory;
        this.qr = qr;
        this.audit = audit;
        this.enabled = enabled;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void issue(String attemptId, LocalDateTime issuedAt) {
        if (!enabled) return;

        var holder = jdbc.queryForObject("""
                SELECT u.first_name, u.last_name, v.level
                FROM exam_attempts a JOIN users u ON u.id = a.candidate_id
                JOIN exam_sessions s ON s.id = a.session_id
                JOIN exam_template_versions v ON v.id = s.template_version_id
                WHERE a.id = UUID_TO_BIN(?) AND a.status = 'FINALIZED' AND a.passed = TRUE
                """, (row, index) -> new Holder(row.getString(1) + " " + row.getString(2), row.getString(3)), attemptId);
        int year = issuedAt.getYear();
        jdbc.update("""
                INSERT INTO test_certificate_sequences (issue_year, next_value) VALUES (?, 1)
                ON DUPLICATE KEY UPDATE next_value = next_value
                """, year);
        long sequence = jdbc.queryForObject("""
                SELECT next_value FROM test_certificate_sequences WHERE issue_year = ? FOR UPDATE
                """, Long.class, year);
        if (sequence > 10000) {
            jdbc.update("INSERT INTO admin_notifications(kind,target_id) VALUES ('CERTIFICATE_LIMIT',UUID_TO_BIN(?))",attemptId);
            return;
        }
        String number = String.format(Locale.ROOT, "ARMP-%04d-%04d", year, sequence);
        UUID token = UUID.randomUUID();
        var signer=signatory.current();
        var identity=CertificateIdentity.forCandidate(jdbc,attemptId);
        byte[] pdf = TestCertificatePdf.render(number, 1, holder.name(), holder.level(), issuedAt.toLocalDate(),
                qr.url(token), signer,identity);
        jdbc.update("UPDATE test_certificate_sequences SET next_value = next_value + 1 WHERE issue_year = ?", year);
        jdbc.update("""
                INSERT INTO test_certificates (attempt_id, certificate_number, issued_at, pdf, holder_name, qr_token)
                VALUES (UUID_TO_BIN(?), ?, ?, ?, ?, UUID_TO_BIN(?))
                """, attemptId, number, issuedAt, pdf, holder.name(), token.toString());
        jdbc.update("UPDATE test_certificates SET holder_nni=?,holder_birth_date=?,holder_birth_place=? WHERE attempt_id=UUID_TO_BIN(?)",identity.nni(),identity.birthDate(),identity.birthPlace(),attemptId);
        if(signer!=null) jdbc.update("UPDATE test_certificates SET signatory_id=UUID_TO_BIN(?) WHERE attempt_id=UUID_TO_BIN(?)",signer.id(),attemptId);
        audit.append(null, AuditLog.Action.TEST_CERTIFICATE_ISSUED, attemptId, null);
    }

    private record Holder(String name, String level) {}
}
