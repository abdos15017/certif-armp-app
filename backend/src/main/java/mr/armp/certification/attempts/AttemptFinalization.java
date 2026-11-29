package mr.armp.certification.attempts;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import mr.armp.certification.audit.AuditLog;
import mr.armp.certification.certificates.TestCertificates;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AttemptFinalization {
    private final JdbcTemplate jdbc;
    private final TestCertificates certificates;
    private final AuditLog audit;

    public AttemptFinalization(JdbcTemplate jdbc, TestCertificates certificates, AuditLog audit) {
        this.jdbc = jdbc;
        this.certificates = certificates;
        this.audit = audit;
    }

    @Transactional
    public Receipt submit(String id, String candidate, String generation) {
        String sessionId = jdbc.queryForList("""
                SELECT BIN_TO_UUID(session_id) FROM exam_attempts
                WHERE id = UUID_TO_BIN(?) AND candidate_id = UUID_TO_BIN(?)
                """, String.class, id, candidate).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND"));
        var session = lockSession(sessionId);
        if (generation == null || jdbc.queryForList("""
                SELECT id FROM users WHERE id = UUID_TO_BIN(?) AND status = 'ACTIVE'
                    AND candidate_login_generation = ? FOR UPDATE
                """, candidate, generation).isEmpty()) {
            throw failure(HttpStatus.UNAUTHORIZED, "SESSION_REPLACED");
        }
        var now = serverTime();
        var deadline = jdbc.queryForObject("SELECT expires_at FROM exam_attempts WHERE id=UUID_TO_BIN(?)", LocalDateTime.class, id);
        if (!session.status().equals("RUNNING") || deadline == null || !now.isBefore(deadline)) {
            throw failure(HttpStatus.CONFLICT, "ATTEMPT_CLOSED");
        }
        if(jdbc.queryForObject("SELECT COUNT(*) FROM exam_attempts WHERE id=UUID_TO_BIN(?) AND last_seen_at<TIMESTAMPADD(SECOND,-30,UTC_TIMESTAMP(6))",Integer.class,id)>0)throw failure(HttpStatus.CONFLICT,"NETWORK_INTERRUPTED");
        return finalizeAttempt(id, candidate, now, "SUBMITTED", session.threshold());
    }

    @Transactional
    public void expire(String sessionId) {
        var session = lockSession(sessionId);
        var now = serverTime();
        if (!session.status().equals("RUNNING")) {
            return;
        }
        var attempts = jdbc.query("""
                SELECT BIN_TO_UUID(id), BIN_TO_UUID(candidate_id) FROM exam_attempts
                WHERE session_id = UUID_TO_BIN(?) AND status = 'IN_PROGRESS' AND expires_at <= UTC_TIMESTAMP(6) ORDER BY candidate_id
                """, (row, index) -> new Pending(row.getString(1), row.getString(2)), sessionId);
        for (var attempt : attempts) {
            jdbc.queryForList("SELECT id FROM users WHERE id = UUID_TO_BIN(?) FOR UPDATE", attempt.candidate());
            finalizeAttempt(attempt.id(), attempt.candidate(), now, "EXPIRED", session.threshold());
        }
        if (session.openEnded()) return;
        if (session.expiresAt() == null || now.isBefore(session.expiresAt())) return;
        jdbc.update("""
                UPDATE session_enrollments e
                LEFT JOIN exam_attempts a ON a.session_id = e.session_id AND a.candidate_id = e.candidate_id
                SET e.absent_at = ?
                WHERE e.session_id = UUID_TO_BIN(?) AND a.id IS NULL
                """, now, sessionId);
        jdbc.update("UPDATE exam_sessions SET status = 'COMPLETED' WHERE id = UUID_TO_BIN(?)", sessionId);
        audit.append(null, AuditLog.Action.SESSION_COMPLETED, sessionId, AuditLog.Detail.DEADLINE);
    }

    List<String> dueSessions() {
        return jdbc.queryForList("""
                SELECT BIN_TO_UUID(id) FROM exam_sessions
                WHERE status = 'RUNNING' AND (expires_at <= UTC_TIMESTAMP(6) OR EXISTS (SELECT 1 FROM exam_attempts a WHERE a.session_id=exam_sessions.id AND a.status='IN_PROGRESS' AND a.expires_at <= UTC_TIMESTAMP(6)))
                ORDER BY expires_at, id LIMIT 50
                """, String.class);
    }

    private Receipt finalizeAttempt(String id, String candidate, LocalDateTime at, String reason, BigDecimal threshold) {
        String status = jdbc.queryForObject("SELECT status FROM exam_attempts WHERE id = UUID_TO_BIN(?) FOR UPDATE",
                String.class, id);
        if (!"IN_PROGRESS".equals(status)) throw failure(HttpStatus.CONFLICT, "ATTEMPT_CLOSED");
        var counts = jdbc.queryForObject("""
                SELECT COUNT(*), COALESCE(SUM(CASE WHEN a.selected_option_code = v.correct_code THEN 1 ELSE 0 END), 0)
                FROM attempt_questions p
                JOIN question_versions v ON v.id = p.question_version_id
                LEFT JOIN attempt_answers a ON a.attempt_id = p.attempt_id AND a.question_version_id = p.question_version_id
                WHERE p.attempt_id = UUID_TO_BIN(?)
                """, (row, index) -> new Counts(row.getInt(1), row.getInt(2)), id);
        boolean passed = BigDecimal.valueOf(counts.correct()).movePointRight(2)
                .compareTo(threshold.multiply(BigDecimal.valueOf(counts.total()))) >= 0;
        jdbc.update("""
                UPDATE exam_attempts SET status = 'FINALIZED', finalized_at = ?, finish_reason = ?,
                    correct_count = ?, question_count = ?, passed = ? WHERE id = UUID_TO_BIN(?)
                """, at, reason, counts.correct(), counts.total(), passed, id);
        jdbc.update("""
                UPDATE users SET status = 'DISABLED_AFTER_EXAM', failed_attempts = 0, locked_at = NULL,
                    session_epoch = ?
                WHERE id = UUID_TO_BIN(?) AND status IN ('ACTIVE', 'LOCKED')
                """, id, candidate);
        if (passed) certificates.issue(id, at);
        boolean submitted = reason.equals("SUBMITTED");
        audit.append(submitted ? candidate : null, AuditLog.Action.ATTEMPT_FINALIZED, id,
                submitted ? AuditLog.Detail.SUBMITTED : AuditLog.Detail.DEADLINE);
        return new Receipt(id, "FINALIZED", at.toInstant(ZoneOffset.UTC));
    }

    private LockedSession lockSession(String id) {
        return jdbc.query("""
                SELECT s.status, s.expires_at, v.pass_threshold, s.open_ended FROM exam_sessions s
                JOIN exam_template_versions v ON v.id = s.template_version_id
                WHERE s.id = UUID_TO_BIN(?) FOR UPDATE OF s
                """, (row, index) -> new LockedSession(row.getString(1), row.getObject(2, LocalDateTime.class),
                row.getBigDecimal(3), row.getBoolean(4)), id).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND"));
    }

    private LocalDateTime serverTime() {
        return jdbc.queryForObject("SELECT UTC_TIMESTAMP(6)", LocalDateTime.class);
    }

    private static ResponseStatusException failure(HttpStatus status, String code) {
        var failure = new ResponseStatusException(status, code);
        failure.getBody().setProperty("code", code);
        return failure;
    }

    public record Receipt(String id, String status, Instant finalizedAt) {}
    private record Pending(String id, String candidate) {}
    private record Counts(int total, int correct) {}
    private record LockedSession(String status, LocalDateTime expiresAt, BigDecimal threshold, boolean openEnded) {}
}
