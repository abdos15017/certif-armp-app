package mr.armp.certification.reporting;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

@Service
class WorkflowReporting {
    private final NamedParameterJdbcTemplate jdbc;

    WorkflowReporting(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<ActivityCount> activity(LocalDate from, LocalDate to) {
        return jdbc.query("""
                SELECT action, COUNT(*) AS total
                FROM audit_events
                WHERE (:dateFrom IS NULL OR occurred_at >= :dateFrom)
                    AND (:dateTo IS NULL OR occurred_at < :dateTo)
                GROUP BY action ORDER BY action
                """, Reporting.dateParameters(from, to),
                (row, index) -> new ActivityCount(row.getString("action"), row.getLong("total")));
    }

    QuestionQueue questions() {
        return jdbc.getJdbcOperations().queryForObject("""
                SELECT COUNT(*) FROM question_versions WHERE status = 'PENDING_MANAGER_APPROVAL'
                """, (row, index) -> new QuestionQueue(row.getLong(1)));
    }

    PedagogicalActivity pedagogy(LocalDate from, LocalDate to) {
        return jdbc.queryForObject("""
                SELECT COUNT(CASE WHEN e.action = 'QUESTION_CREATED' THEN 1 END),
                    COUNT(CASE WHEN e.action = 'QUESTION_REVISED' THEN 1 END),
                    COUNT(CASE WHEN e.action = 'QUESTION_SUBMITTED' THEN 1 END),
                    COUNT(CASE WHEN e.action = 'QUESTION_APPROVED' THEN 1 END),
                    COUNT(CASE WHEN e.action = 'QUESTION_REJECTED' THEN 1 END),
                    COUNT(b.id),
                    COALESCE(SUM(CAST(JSON_UNQUOTE(JSON_EXTRACT(b.report, '$.accepted')) AS UNSIGNED)), 0),
                    COALESCE(SUM(CAST(JSON_UNQUOTE(JSON_EXTRACT(b.report, '$.ignored')) AS UNSIGNED)), 0),
                    COALESCE(SUM(CAST(JSON_UNQUOTE(JSON_EXTRACT(b.report, '$.rejected')) AS UNSIGNED)), 0)
                FROM audit_events e
                LEFT JOIN question_import_batches b
                    ON e.action = 'QUESTION_IMPORT_COMMITTED' AND b.id = e.target_id AND b.report IS NOT NULL
                WHERE e.action IN ('QUESTION_CREATED', 'QUESTION_REVISED', 'QUESTION_SUBMITTED',
                    'QUESTION_APPROVED', 'QUESTION_REJECTED', 'QUESTION_IMPORT_COMMITTED')
                    AND (:dateFrom IS NULL OR e.occurred_at >= :dateFrom)
                    AND (:dateTo IS NULL OR e.occurred_at < :dateTo)
                """, Reporting.dateParameters(from, to), (row, index) -> new PedagogicalActivity(
                row.getLong(1), row.getLong(2), row.getLong(3), row.getLong(4), row.getLong(5),
                row.getLong(6), row.getLong(7), row.getLong(8), row.getLong(9)));
    }

    AdminQueue admin() {
        return jdbc.getJdbcOperations().queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM exam_template_versions WHERE status = 'SUBMITTED'),
                    (SELECT COUNT(*) FROM test_certificate_requests WHERE status = 'PENDING' AND action = 'REVOKE'),
                    (SELECT COUNT(*) FROM test_certificate_requests WHERE status = 'PENDING' AND action = 'REINSTATE')
                """, (row, index) -> new AdminQueue(row.getLong(1), row.getLong(2), row.getLong(3)));
    }

    record ActivityCount(String action, long total) {}
    record QuestionQueue(long pendingQuestions) {}
    record PedagogicalActivity(long questionsCreated, long questionsRevised, long questionsSubmitted,
                               long questionsApproved, long questionsRejected, long importsCommitted,
                               long rowsAccepted, long rowsIgnored, long rowsRejected) {}
    record AdminQueue(long submittedTemplates, long pendingRevocations, long pendingReinstatements) {}
}
