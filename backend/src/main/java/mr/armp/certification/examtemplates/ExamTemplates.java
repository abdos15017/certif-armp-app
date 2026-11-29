package mr.armp.certification.examtemplates;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import mr.armp.certification.sessions.SessionCancellation;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class ExamTemplates {
    private static final List<String> LEVELS = List.of("BEGINNER", "INTERMEDIATE", "ADVANCED");
    private final JdbcTemplate jdbc;
    private final SessionCancellation cancellations;
    private final AuditLog audit;

    ExamTemplates(JdbcTemplate jdbc, SessionCancellation cancellations, AuditLog audit) {
        this.jdbc = jdbc;
        this.cancellations = cancellations;
        this.audit = audit;
    }

    List<Summary> list(int page) {
        if (page < 0) throw failure(HttpStatus.BAD_REQUEST);
        return jdbc.query("""
                SELECT BIN_TO_UUID(t.id), t.code, BIN_TO_UUID(v.id), v.version_no, v.title, v.status
                FROM exam_templates t JOIN exam_template_versions v ON v.template_id = t.id
                WHERE v.version_no = (SELECT MAX(x.version_no) FROM exam_template_versions x WHERE x.template_id = t.id)
                ORDER BY t.code LIMIT 100 OFFSET ?
                """, (row, index) -> new Summary(row.getString(1), row.getString(2), row.getString(3),
                row.getInt(4), row.getString(5), row.getString(6)), 100L * page);
    }

    @Transactional(readOnly = true)
    public Version read(String id) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(v.template_id), t.code, v.version_no, v.title, v.level,
                       v.question_count, v.duration_minutes, v.pass_threshold, v.status
                FROM exam_template_versions v JOIN exam_templates t ON t.id = v.template_id
                WHERE v.id = UUID_TO_BIN(?)
                """, (row, index) -> new Version(id, row.getString(1), row.getString(2), row.getInt(3),
                row.getString(4), row.getString(5), row.getInt(6), row.getInt(7), row.getBigDecimal(8),
                row.getString(9), List.of()), id).stream().findFirst().map(version -> version.withCategories(
                jdbc.queryForList("""
                        SELECT BIN_TO_UUID(category_id) FROM exam_template_categories
                        WHERE version_id = UUID_TO_BIN(?) ORDER BY category_id
                        """, String.class, id))).orElseThrow(() -> failure(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Version create(String manager, String code, Parameters parameters) {
        code = "MOD-" + UUID.randomUUID();
        String id = UUID.randomUUID().toString();
        try {
            jdbc.update("""
                    INSERT INTO exam_templates (id, code, created_by) VALUES (UUID_TO_BIN(?), ?, UUID_TO_BIN(?))
                    """, id, code, manager);
        } catch (DuplicateKeyException conflict) {
            throw failure(HttpStatus.CONFLICT);
        }
        var created = append(manager, id, 1, parameters);
        audit.append(manager, AuditLog.Action.MODEL_CREATED, created.id(), null);
        return created;
    }

    @Transactional
    public Version revise(String manager, String templateId, String baseVersion, Parameters parameters) {
        lock(templateId);
        Current current = current(templateId);
        if (!current.id().equals(baseVersion)) throw failure(HttpStatus.CONFLICT);
        Version revised = append(manager, templateId, current.number() + 1, parameters);
        jdbc.update("""
                UPDATE exam_template_versions SET status = 'SUPERSEDED'
                WHERE id = UUID_TO_BIN(?) AND status <> 'REJECTED'
                """, current.id());
        if (current.status().equals("ACTIVE")) {
            cancellations.modelRevised(current.id(), manager);
        }
        audit.append(manager, AuditLog.Action.MODEL_REVISED, revised.id(), null);
        return revised;
    }

    @Transactional
    public Version transition(String actor, String templateId, String versionId, Decision decision) {
        lock(templateId);
        Current current = current(templateId);
        if (!current.id().equals(versionId) || !current.status().equals(decision.from)) {
            throw failure(HttpStatus.CONFLICT);
        }

        switch (decision) {
            case SUBMIT -> jdbc.update("UPDATE exam_template_versions SET status = 'SUBMITTED' WHERE id = UUID_TO_BIN(?)",
                    versionId);
            case APPROVE, REJECT -> jdbc.update("""
                    UPDATE exam_template_versions SET status = ?, reviewed_by = UUID_TO_BIN(?),
                        reviewed_at = UTC_TIMESTAMP(6) WHERE id = UUID_TO_BIN(?)
                    """, decision == Decision.APPROVE ? "APPROVED" : "REJECTED", actor, versionId);
            case ACTIVATE -> {
                boolean archived = Boolean.TRUE.equals(jdbc.queryForObject("""
                        SELECT EXISTS(SELECT 1 FROM exam_template_categories c
                            JOIN question_categories q ON q.id = c.category_id
                            WHERE c.version_id = UUID_TO_BIN(?) AND q.archived_at IS NOT NULL)
                        """, Boolean.class, versionId));
                if (archived) throw failure(HttpStatus.CONFLICT);
                jdbc.update("""
                        UPDATE exam_template_versions SET status = 'ACTIVE', activated_by = UUID_TO_BIN(?),
                            activated_at = UTC_TIMESTAMP(6) WHERE id = UUID_TO_BIN(?)
                        """, actor, versionId);
            }
        }
        if (decision == Decision.ACTIVATE) {
            String sessionId = UUID.randomUUID().toString();
            jdbc.update("""
                INSERT INTO exam_sessions(id,template_version_id,scheduled_at,scheduled_end_at,created_by,open_ended,individual_draw,title)
                SELECT UUID_TO_BIN(?),id,UTC_TIMESTAMP(6),NULL,UUID_TO_BIN(?),TRUE,TRUE,CONCAT('Session ',title)
                FROM exam_template_versions WHERE id=UUID_TO_BIN(?)
                """, sessionId,actor,versionId);
            audit.append(actor,AuditLog.Action.SESSION_SCHEDULED,sessionId,null);
        }
        audit.append(actor, decision.auditAction, versionId, null);
        return read(versionId);
    }

    private Version append(String manager, String templateId, int number, Parameters input) {
        if (input == null || !validText(input.title(), 200) || input.level() == null || !LEVELS.contains(input.level())) {
            throw failure(HttpStatus.BAD_REQUEST);
        }
        int count = input.questionCount() == null ? 80 : input.questionCount();
        int duration = input.durationMinutes() == null ? 60 : input.durationMinutes();
        BigDecimal threshold = input.passThreshold() == null ? BigDecimal.valueOf(50) : input.passThreshold();
        List<UUID> categories = input.categoryIds() == null ? List.of() : input.categoryIds();
        if (count < 1 || duration < 1 || threshold.signum() < 0 || threshold.compareTo(BigDecimal.valueOf(100)) > 0
                || threshold.stripTrailingZeros().scale() > 2
                || categories.stream().anyMatch(java.util.Objects::isNull)
                || categories.stream().distinct().count() != categories.size()) {
            throw failure(HttpStatus.BAD_REQUEST);
        }
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO exam_template_versions (id, template_id, version_no, title, level, question_count,
                    duration_minutes, pass_threshold, created_by)
                VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, ?, ?, ?, ?, ?, UUID_TO_BIN(?))
                """, id, templateId, number, input.title(), input.level(), count, duration, threshold, manager);
        for (UUID category : categories.stream().sorted().toList()) {
            var active = jdbc.query("""
                    SELECT archived_at IS NULL FROM question_categories WHERE id = UUID_TO_BIN(?) FOR UPDATE
                    """, (row, index) -> row.getBoolean(1), category.toString());
            if (active.isEmpty() || !active.getFirst()) throw failure(HttpStatus.CONFLICT);
            jdbc.update("INSERT INTO exam_template_categories VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?))",
                    id, category.toString());
        }
        return read(id);
    }

    private void lock(String id) {
        if (jdbc.queryForList("SELECT id FROM exam_templates WHERE id = UUID_TO_BIN(?) FOR UPDATE", id).isEmpty()) {
            throw failure(HttpStatus.NOT_FOUND);
        }
    }

    private Current current(String id) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(id), version_no, status FROM exam_template_versions WHERE template_id = UUID_TO_BIN(?)
                ORDER BY version_no DESC LIMIT 1 FOR UPDATE
                """, (row, index) -> new Current(row.getString(1), row.getInt(2), row.getString(3)), id).getFirst();
    }

    private static boolean validText(String value, int max) {
        return value != null && !value.isBlank() && value.length() <= max && value.equals(value.strip());
    }

    private static ResponseStatusException failure(HttpStatus status) {
        return new ResponseStatusException(status);
    }

    enum Decision {
        SUBMIT("DRAFT", AuditLog.Action.MODEL_SUBMITTED),
        APPROVE("SUBMITTED", AuditLog.Action.MODEL_APPROVED),
        REJECT("SUBMITTED", AuditLog.Action.MODEL_REJECTED),
        ACTIVATE("APPROVED", AuditLog.Action.MODEL_ACTIVATED);

        private final String from;
        private final AuditLog.Action auditAction;

        Decision(String from, AuditLog.Action auditAction) {
            this.from = from;
            this.auditAction = auditAction;
        }
    }

    record Parameters(String title, String level, Integer questionCount, Integer durationMinutes,
                      BigDecimal passThreshold, List<UUID> categoryIds) {}
    record Summary(String templateId, String code, String id, int versionNo, String title, String status) {}
    record Version(String id, String templateId, String code, int versionNo, String title, String level,
                   int questionCount, int durationMinutes, BigDecimal passThreshold, String status,
                   List<String> categoryIds) {
        Version withCategories(List<String> categories) {
            return new Version(id, templateId, code, versionNo, title, level, questionCount, durationMinutes,
                    passThreshold, status, categories);
        }
    }
    private record Current(String id, int number, String status) {}
}
