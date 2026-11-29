package mr.armp.certification.sessions;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class SessionScheduling {
    private final JdbcTemplate jdbc;
    private final AuditLog audit;

    SessionScheduling(JdbcTemplate jdbc, AuditLog audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    @Transactional
    public Session schedule(String manager, Schedule input) {
        if (input.templateId() == null || input.scheduledAt() == null || input.candidateIds() == null
                || input.candidateIds().isEmpty() || input.candidateIds().stream().anyMatch(java.util.Objects::isNull)
                || input.candidateIds().stream().distinct().count() != input.candidateIds().size()
                || !input.scheduledAt().isAfter(Instant.now())
                || input.scheduledAt().isAfter(Instant.parse("9999-12-31T23:59:59Z"))) {
            throw failure(HttpStatus.BAD_REQUEST, "SESSION_PARAMETERS_INVALID");
        }
        String templateId = input.templateId().toString();
        if (jdbc.queryForList("SELECT id FROM exam_templates WHERE id = UUID_TO_BIN(?) FOR UPDATE", templateId).isEmpty()) {
            throw failure(HttpStatus.NOT_FOUND, "TEMPLATE_NOT_FOUND");
        }
        var active = jdbc.query("""
                SELECT BIN_TO_UUID(id), level, question_count, duration_minutes FROM exam_template_versions
                WHERE active_template_id = UUID_TO_BIN(?) FOR UPDATE
                """, (row, index) -> new ActiveTemplate(row.getString(1), row.getString(2), row.getInt(3),
                row.getInt(4)), templateId).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.CONFLICT, "TEMPLATE_NOT_ACTIVE"));

        LocalDateTime start = LocalDateTime.ofInstant(input.scheduledAt().truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC);
        boolean openEnded = !Boolean.FALSE.equals(input.openEnded());
        LocalDateTime end = openEnded ? null : start.plusMinutes(active.durationMinutes());
        if (end != null && end.getYear() > 9999) throw failure(HttpStatus.BAD_REQUEST, "SESSION_PARAMETERS_INVALID");

        var candidates = input.candidateIds().stream().sorted().map(UUID::toString).toList();
        for (String candidate : candidates) {
            if (jdbc.queryForList("""
                    SELECT id FROM users WHERE id = UUID_TO_BIN(?) AND role = 'CANDIDATE' FOR UPDATE
                    """, candidate).isEmpty()) {
                throw failure(HttpStatus.BAD_REQUEST, "CANDIDATE_INVALID");
            }
            if (!jdbc.queryForList("""
                    SELECT s.id FROM session_enrollments e JOIN exam_sessions s ON s.id = e.session_id
                    WHERE e.candidate_id = UUID_TO_BIN(?) AND s.status IN ('SCHEDULED', 'RUNNING')
                        AND s.open_ended = FALSE AND ? IS NOT NULL AND s.scheduled_at < ? AND s.scheduled_end_at > ?
                    LIMIT 1 FOR UPDATE
                    """, candidate, end, end, start).isEmpty()) {
                throw failure(HttpStatus.CONFLICT, "CANDIDATE_SCHEDULE_OVERLAP");
            }
        }

        var pools = eligiblePools(active);
        if (pools.stream().mapToLong(pool -> pool.ids().size()).sum() < active.count()) {
            throw failure(HttpStatus.CONFLICT, "EXAM_BANK_CAPACITY_INSUFFICIENT");
        }
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO exam_sessions (id, template_version_id, scheduled_at, scheduled_end_at, created_by, open_ended, individual_draw)
                VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, ?, UUID_TO_BIN(?), ?, TRUE)
                """, id, active.id(), start, end, manager, openEnded);
        jdbc.batchUpdate("""
                INSERT INTO session_enrollments (session_id, candidate_id) VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?))
                """, candidates.stream().map(candidate -> new Object[]{id, candidate}).toList());
        for (String candidate : candidates) {
            var selected = ProportionalDraw.select(pools, active.count());
            jdbc.batchUpdate("""
                    INSERT IGNORE INTO session_questions (session_id, question_version_id) VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?))
                    """, selected.stream().map(question -> new Object[]{id, question}).toList());
            jdbc.batchUpdate("""
                    INSERT INTO enrollment_questions (session_id, candidate_id, question_version_id)
                    VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), UUID_TO_BIN(?))
                    """, selected.stream().map(question -> new Object[]{id, candidate, question}).toList());
        }
        jdbc.update("UPDATE exam_sessions s JOIN exam_template_versions v ON v.id=s.template_version_id SET s.title=CONCAT('Session ',v.title) WHERE s.id=UUID_TO_BIN(?)",id);
        audit.append(manager, AuditLog.Action.SESSION_SCHEDULED, id, null);
        return read(id);
    }

    @Transactional
    public Session enroll(String id, String manager, List<UUID> ids) {
        if(ids==null || ids.isEmpty() || ids.stream().anyMatch(java.util.Objects::isNull)) throw failure(HttpStatus.BAD_REQUEST,"CANDIDATE_INVALID");
        var version=jdbc.query("""
            SELECT BIN_TO_UUID(v.id),v.level,v.question_count,v.duration_minutes
            FROM exam_sessions s JOIN exam_template_versions v ON v.id=s.template_version_id
            WHERE s.id=UUID_TO_BIN(?) AND s.status IN ('SCHEDULED','RUNNING')
              AND (s.expires_at IS NULL OR s.expires_at>UTC_TIMESTAMP(6)) FOR UPDATE OF s
            """,(r,i)->new ActiveTemplate(r.getString(1),r.getString(2),r.getInt(3),r.getInt(4)),id)
            .stream().findFirst().orElseThrow(()->failure(HttpStatus.CONFLICT,"SESSION_TRANSITION_INVALID"));
        var pools=eligiblePools(version);
        for(String candidate:ids.stream().distinct().sorted().map(UUID::toString).toList()) {
            if(jdbc.queryForList("SELECT id FROM users WHERE id=UUID_TO_BIN(?) AND role='CANDIDATE' AND status='ACTIVE' FOR UPDATE",candidate).isEmpty()) throw failure(HttpStatus.CONFLICT,"CANDIDATE_INVALID");
            if(jdbc.queryForObject("SELECT COUNT(*) FROM session_enrollments WHERE session_id=UUID_TO_BIN(?) AND candidate_id=UUID_TO_BIN(?)",Integer.class,id,candidate)>0) continue;
            boolean individual=Boolean.TRUE.equals(jdbc.queryForObject("SELECT individual_draw FROM exam_sessions WHERE id=UUID_TO_BIN(?)",Boolean.class,id));
            if(individual && pools.stream().mapToLong(pool->pool.ids().size()).sum()<version.count())throw failure(HttpStatus.CONFLICT,"EXAM_BANK_CAPACITY_INSUFFICIENT");
            var selected=individual ? ProportionalDraw.select(pools,version.count()) : jdbc.queryForList("SELECT BIN_TO_UUID(question_version_id) FROM session_questions WHERE session_id=UUID_TO_BIN(?)",String.class,id);
            if(selected.size()!=version.count()) throw failure(HttpStatus.CONFLICT,"EXAM_BANK_CAPACITY_INSUFFICIENT");
            jdbc.update("INSERT INTO session_enrollments(session_id,candidate_id,admission,decided_by,decided_at) VALUES(UUID_TO_BIN(?),UUID_TO_BIN(?),'ADMITTED',UUID_TO_BIN(?),UTC_TIMESTAMP(6))",id,candidate,manager);
            for(String q:selected) {
                jdbc.update("INSERT IGNORE INTO session_questions(session_id,question_version_id) VALUES(UUID_TO_BIN(?),UUID_TO_BIN(?))",id,q);
                if(individual)jdbc.update("INSERT INTO enrollment_questions VALUES(UUID_TO_BIN(?),UUID_TO_BIN(?),UUID_TO_BIN(?))",id,candidate,q);
            }
            audit.append(manager,AuditLog.Action.SESSION_ENROLLED,id,null);
        }
        return read(id);
    }

    Session read(String id) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(s.template_version_id), s.scheduled_at, s.scheduled_end_at, s.status,
                    s.cancellation_reason,
                    (SELECT question_count FROM exam_template_versions v WHERE v.id = s.template_version_id),
                    (SELECT COUNT(*) FROM session_enrollments e WHERE e.session_id = s.id), s.approved_at IS NOT NULL, s.open_ended, s.title
                FROM exam_sessions s WHERE s.id = UUID_TO_BIN(?)
                """, (row, index) -> new Session(id, row.getString(1),
                row.getObject(2, LocalDateTime.class).toInstant(ZoneOffset.UTC),
                row.getObject(3, LocalDateTime.class) == null ? null : row.getObject(3, LocalDateTime.class).toInstant(ZoneOffset.UTC),
                row.getString(4), row.getString(5), row.getInt(6), row.getInt(7), row.getBoolean(8), row.getBoolean(9), row.getString(10)), id)
                .stream().findFirst().orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND"));
    }

    private List<ProportionalDraw.Pool> eligiblePools(ActiveTemplate template) {
        var byCategory = new LinkedHashMap<String, List<String>>();
        jdbc.query("""
                SELECT c.code, BIN_TO_UUID(v.id)
                FROM question_versions v JOIN question_categories c ON c.id = v.category_id
                WHERE v.status = 'APPROVED' AND v.level = ? AND c.archived_at IS NULL
                    AND (NOT EXISTS (SELECT 1 FROM exam_template_categories WHERE version_id = UUID_TO_BIN(?))
                        OR EXISTS (SELECT 1 FROM exam_template_categories
                                   WHERE version_id = UUID_TO_BIN(?) AND category_id = c.id))
                    AND NOT EXISTS (SELECT 1 FROM question_versions newer WHERE newer.question_id = v.question_id
                                    AND newer.status = 'APPROVED' AND newer.version_no > v.version_no)
                """, row -> {
                    byCategory.computeIfAbsent(row.getString(1), ignored -> new ArrayList<>()).add(row.getString(2));
                }, template.level(), template.id(), template.id());
        return byCategory.entrySet().stream()
                .map(entry -> new ProportionalDraw.Pool(entry.getKey(), entry.getValue())).toList();
    }

    private static ResponseStatusException failure(HttpStatus status, String code) {
        var exception = new ResponseStatusException(status, code);
        exception.getBody().setProperty("code", code);
        return exception;
    }

    record Schedule(UUID templateId, Instant scheduledAt, List<UUID> candidateIds, Boolean openEnded) {}
    record Session(String id, String templateVersionId, Instant scheduledAt, Instant scheduledEndAt,
                   String status, String cancellationReason, int questionCount, int candidateCount, boolean approved, boolean openEnded, String title) {}
    private record ActiveTemplate(String id, String level, int count, int durationMinutes) {}
}
