package mr.armp.certification.sessions;

import mr.armp.certification.audit.AuditLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionCancellation {
    private final JdbcTemplate jdbc;
    private final AuditLog audit;

    public SessionCancellation(JdbcTemplate jdbc, AuditLog audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void modelRevised(String versionId, String managerId) {
        var affected = jdbc.queryForList("""
                SELECT BIN_TO_UUID(id) FROM exam_sessions
                WHERE template_version_id = UUID_TO_BIN(?) AND status IN ('SCHEDULED', 'RUNNING')
                ORDER BY id FOR UPDATE
                """, String.class, versionId);
        jdbc.update("""
                UPDATE exam_sessions SET status = 'CANCELLED', cancelled_at = UTC_TIMESTAMP(6),
                    cancelled_by = UUID_TO_BIN(?), cancellation_reason = 'MODEL_REVISED'
                WHERE template_version_id = UUID_TO_BIN(?) AND status IN ('SCHEDULED', 'RUNNING')
                """, managerId, versionId);
        jdbc.update("""
                UPDATE exam_attempts a JOIN exam_sessions s ON s.id = a.session_id
                SET a.status = 'CANCELLED', a.cancelled_at = s.cancelled_at
                WHERE s.template_version_id = UUID_TO_BIN(?) AND s.status = 'CANCELLED'
                    AND a.status IN ('IN_PROGRESS', 'FINALIZED')
                """, versionId);
        for (String id : affected) {
            audit.append(managerId, AuditLog.Action.SESSION_CANCELLED, id, AuditLog.Detail.MODEL_REVISED);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void incident(String sessionId, String managerId, String detail) {
        jdbc.update("""
                UPDATE exam_sessions SET status = 'CANCELLED', cancelled_at = UTC_TIMESTAMP(6),
                    cancelled_by = UUID_TO_BIN(?), cancellation_reason = 'COLLECTIVE_INCIDENT', incident_detail = ?
                WHERE id = UUID_TO_BIN(?)
                """, managerId, detail, sessionId);
        jdbc.update("""
                UPDATE exam_attempts a JOIN exam_sessions s ON s.id = a.session_id
                SET a.status = 'CANCELLED', a.cancelled_at = s.cancelled_at
                WHERE s.id = UUID_TO_BIN(?) AND a.status IN ('IN_PROGRESS', 'FINALIZED')
                """, sessionId);
        audit.append(managerId, AuditLog.Action.SESSION_CANCELLED, sessionId, AuditLog.Detail.COLLECTIVE_INCIDENT);
    }
}
