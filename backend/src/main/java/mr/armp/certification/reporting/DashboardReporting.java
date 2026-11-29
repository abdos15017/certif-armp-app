package mr.armp.certification.reporting;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DashboardReporting {
    private final JdbcTemplate jdbc;

    DashboardReporting(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Dashboard overview() {
        var exams = jdbc.query("""
                SELECT t.code, SUM(a.passed = TRUE), SUM(a.passed = FALSE), MAX(v.title)
                FROM exam_attempts a
                JOIN exam_sessions s ON s.id = a.session_id
                JOIN exam_template_versions v ON v.id = s.template_version_id
                JOIN exam_templates t ON t.id = v.template_id
                WHERE a.status = 'FINALIZED' AND s.status <> 'CANCELLED'
                GROUP BY t.id, t.code ORDER BY MAX(a.finalized_at) DESC, t.code LIMIT 12
                """, (row, index) -> new Exam(row.getString(1), row.getLong(2), row.getLong(3), row.getString(4)));
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        var activity = jdbc.query("""
                SELECT DATE(occurred_at), COUNT(*) FROM audit_events
                WHERE action IN ('QUESTION_CREATED', 'QUESTION_REVISED', 'QUESTION_SUBMITTED', 'QUESTION_IMPORT_COMMITTED')
                    AND occurred_at >= ? AND occurred_at < ?
                GROUP BY DATE(occurred_at) ORDER BY DATE(occurred_at)
                """, (row, index) -> new Activity(row.getObject(1, LocalDate.class), row.getLong(2)),
                today.minusDays(29).atStartOfDay(), today.plusDays(1).atStartOfDay());
        var questions = jdbc.query("""
                SELECT q.external_code, COUNT(*), MAX(v.prompt_fr)
                FROM session_questions sq
                JOIN question_versions v ON v.id = sq.question_version_id
                JOIN questions q ON q.id = v.question_id
                GROUP BY q.id, q.external_code ORDER BY COUNT(*) DESC, q.external_code LIMIT 6
                """, (row, index) -> new Question(row.getString(1), row.getLong(2), row.getString(3)));
        return new Dashboard(exams, today.minusDays(29), activity, questions);
    }

    record Dashboard(List<Exam> exams, LocalDate activityFrom, List<Activity> activity, List<Question> questions) {}
    record Exam(String code, long passed, long failed, String title) {}
    record Activity(LocalDate date, long total) {}
    record Question(String code, long selections, String prompt) {}
}
