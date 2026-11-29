package mr.armp.certification.reporting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class Reporting {
    static final String FILTERED_SESSIONS = """
            WITH filtered AS (
                SELECT s.id, s.status, s.scheduled_at, s.expires_at, s.approved_at, v.level, COALESCE(s.title COLLATE utf8mb4_bin,v.title COLLATE utf8mb4_bin) AS title
                FROM exam_sessions s JOIN exam_template_versions v ON v.id = s.template_version_id
                WHERE (:dateFrom IS NULL OR s.scheduled_at >= :dateFrom)
                    AND (:dateTo IS NULL OR s.scheduled_at < :dateTo)
                    AND (:sessionId IS NULL OR s.id = UUID_TO_BIN(:sessionId))
                    AND (:templateId IS NULL OR v.template_id = UUID_TO_BIN(:templateId))
                    AND (:level IS NULL OR v.level = :level)
                    AND (:status IS NULL OR s.status = :status)
                    AND (:managerId IS NULL OR s.created_by = UUID_TO_BIN(:managerId))
            )
            """;
    private static final String SESSION_ROLLUP = FILTERED_SESSIONS + """
            , enrollment_stats AS (
                SELECT e.session_id, COUNT(*) AS registered, COUNT(e.absent_at) AS absent
                FROM session_enrollments e JOIN filtered s ON s.id = e.session_id
                GROUP BY e.session_id
            ), attempt_stats AS (
                SELECT a.session_id, COUNT(*) AS finalized,
                    SUM(a.passed = TRUE) AS passed,
                    SUM(GREATEST(0, TIMESTAMPDIFF(SECOND, a.opened_at,
                        LEAST(a.finalized_at, COALESCE(a.expires_at,s.expires_at,a.finalized_at))))) AS duration_seconds,
                    COUNT(c.attempt_id) AS test_certificates,
                    SUM(CASE WHEN c.certificate_state = 'REVOKED' THEN 1 ELSE 0 END) AS test_revoked
                FROM exam_attempts a JOIN filtered s ON s.id = a.session_id
                LEFT JOIN test_certificates c ON c.attempt_id = a.id
                WHERE a.status = 'FINALIZED' AND s.status <> 'CANCELLED'
                GROUP BY a.session_id
            )
            """;
    private static final String METRICS = """
            COUNT(*) AS sessions,
            SUM(s.status = 'SCHEDULED') AS scheduled,
            SUM(s.status = 'RUNNING') AS running,
            SUM(s.status = 'COMPLETED') AS completed,
            SUM(s.status = 'CANCELLED') AS cancelled,
            COALESCE(SUM(e.registered), 0) AS registered,
            COALESCE(SUM(e.absent), 0) AS absent,
            COALESCE(SUM(a.finalized), 0) AS finalized,
            COALESCE(SUM(a.passed), 0) AS passed,
            COALESCE(SUM(a.duration_seconds), 0) AS duration_seconds,
            COALESCE(SUM(a.test_certificates), 0) AS test_certificates,
            COALESCE(SUM(a.test_revoked), 0) AS test_revoked
            """;
    private static final String JOINS = """
            FROM filtered s LEFT JOIN enrollment_stats e ON e.session_id = s.id
            LEFT JOIN attempt_stats a ON a.session_id = s.id
            """;
    private final NamedParameterJdbcTemplate jdbc;

    Reporting(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<LevelReport> overview(SessionFilter filter) {
        return jdbc.query(SESSION_ROLLUP + " SELECT s.level, " + METRICS + JOINS
                + " GROUP BY s.level WITH ROLLUP", parameters(filter),
                (row, index) -> new LevelReport(row.getString("level"), counts(row)));
    }

    List<SessionReport> sessions(SessionFilter filter, int page) {
        return jdbc.query(SESSION_ROLLUP
                + " SELECT BIN_TO_UUID(s.id) AS session_id, MAX(s.title) AS title, s.level, s.status, s.scheduled_at, MAX(s.approved_at IS NOT NULL) AS approved, " + METRICS + JOINS
                + " GROUP BY s.id, s.level, s.status, s.scheduled_at ORDER BY s.scheduled_at DESC, s.id DESC LIMIT 100 OFFSET :offset",
                parameters(filter).addValue("offset", offset(page)),
                (row, index) -> new SessionReport(row.getString("session_id"), row.getString("level"),
                        row.getString("status"), row.getObject("scheduled_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        counts(row), row.getBoolean("approved"), row.getString("title")));
    }

    List<BankReport> bank(UUID categoryId, Level level, int page) {
        return jdbc.query("""
                WITH draws AS (
                    SELECT q.question_version_id, COUNT(*) AS selection_count
                    FROM session_questions q GROUP BY q.question_version_id
                )
                SELECT BIN_TO_UUID(c.id), c.code, v.level, COUNT(*), COUNT(DISTINCT v.question_id),
                    SUM(v.status = 'APPROVED'), SUM(v.status = 'PENDING_MANAGER_APPROVAL'),
                    SUM(v.status = 'ARCHIVED'), COALESCE(SUM(d.selection_count), 0), MAX(c.name_fr)
                FROM question_versions v JOIN question_categories c ON c.id = v.category_id
                LEFT JOIN draws d ON d.question_version_id = v.id
                WHERE (:category IS NULL OR c.id = UUID_TO_BIN(:category))
                    AND (:level IS NULL OR v.level = :level)
                GROUP BY c.id, c.code, v.level ORDER BY c.code, v.level LIMIT 100 OFFSET :offset
                """,
                new MapSqlParameterSource().addValue("category", key(categoryId))
                        .addValue("level", key(level)).addValue("offset", offset(page)),
                (row, index) -> new BankReport(row.getString(1), row.getString(2), row.getString(3),
                        row.getLong(4), row.getLong(5), row.getLong(6), row.getLong(7), row.getLong(8), row.getLong(9), row.getString(10)));
    }

    private static Counts counts(ResultSet row) throws SQLException {
        long finalized = row.getLong("finalized");
        long passed = row.getLong("passed");
        return new Counts(row.getLong("sessions"), row.getLong("scheduled"), row.getLong("running"),
                row.getLong("completed"), row.getLong("cancelled"), row.getLong("registered"), row.getLong("absent"),
                finalized, passed, ratio(BigDecimal.valueOf(passed).movePointRight(2), finalized),
                ratio(BigDecimal.valueOf(row.getLong("duration_seconds")), finalized),
                row.getLong("test_certificates"), row.getLong("test_revoked"));
    }

    private static BigDecimal ratio(BigDecimal numerator, long denominator) {
        return denominator == 0 ? null : numerator.divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    static MapSqlParameterSource parameters(SessionFilter filter) {
        return dateParameters(filter.from(), filter.to())
                .addValue("sessionId", key(filter.sessionId()))
                .addValue("templateId", key(filter.templateId()))
                .addValue("level", key(filter.level()))
                .addValue("status", key(filter.status()))
                .addValue("managerId", key(filter.managerId()));
    }

    static MapSqlParameterSource dateParameters(LocalDate from, LocalDate to) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Période invalide");
        }
        return new MapSqlParameterSource()
                .addValue("dateFrom", from == null ? null : from.atStartOfDay())
                .addValue("dateTo", to == null ? null : to.atStartOfDay());
    }

    static long offset(int page) {
        if (page < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return 100L * page;
    }

    private static String key(Object value) {
        return value == null ? null : value.toString();
    }

    enum Level { BEGINNER, INTERMEDIATE, ADVANCED }
    enum SessionStatus { SCHEDULED, RUNNING, COMPLETED, CANCELLED }

    record SessionFilter(LocalDate from, LocalDate to, UUID sessionId, UUID templateId, Level level,
                         SessionStatus status, UUID managerId) {}
    record Counts(long sessions, long scheduled, long running, long completed, long cancelled, long registered,
                  long absent, long finalized, long passed, BigDecimal successPercent, BigDecimal averageDurationSeconds,
                  long testCertificates, long testRevoked) {}
    record LevelReport(String level, Counts counts) {}
    record SessionReport(String sessionId, String level, String status, java.time.Instant scheduledAt, Counts counts, boolean approved, String title) {}
    record BankReport(String categoryId, String categoryCode, String level, long versions, long questions, long approved,
                      long pending, long archived, long selections, String categoryName) {}
}
