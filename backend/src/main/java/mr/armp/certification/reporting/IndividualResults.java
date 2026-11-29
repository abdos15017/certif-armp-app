package mr.armp.certification.reporting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class IndividualResults {
    private static final String COLUMNS = """
            BIN_TO_UUID(a.id) AS attempt_id, BIN_TO_UUID(a.session_id) AS session_id,
            BIN_TO_UUID(a.candidate_id) AS candidate_id, u.first_name, u.last_name, u.birth_date, u.birth_place, u.nni, u.gender,
            s.level, a.language, a.status, a.finalized_at, a.cancelled_at,
            a.correct_count, a.question_count, a.passed
            """;
    private final NamedParameterJdbcTemplate jdbc;

    IndividualResults(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<Summary> list(Reporting.SessionFilter filter, AttemptStatus attemptStatus, int page) {
        return jdbc.query(Reporting.FILTERED_SESSIONS + " SELECT " + COLUMNS + """
                FROM exam_attempts a JOIN filtered s ON s.id = a.session_id
                JOIN users u ON u.id = a.candidate_id
                WHERE a.status IN ('FINALIZED', 'CANCELLED') AND (:attemptStatus IS NULL OR a.status = :attemptStatus)
                ORDER BY COALESCE(a.cancelled_at, a.finalized_at) DESC, a.id DESC LIMIT 100 OFFSET :offset
                """, Reporting.parameters(filter).addValue("attemptStatus", attemptStatus == null ? null : attemptStatus.name())
                .addValue("offset", Reporting.offset(page)), this::summary);
    }

    @Transactional(readOnly = true)
    public Detail detail(String id) {
        var parameter = new MapSqlParameterSource("id", id);
        Summary result = jdbc.query("SELECT " + COLUMNS + """
                FROM exam_attempts a JOIN users u ON u.id = a.candidate_id
                JOIN exam_sessions session_row ON session_row.id = a.session_id
                JOIN exam_template_versions s ON s.id = session_row.template_version_id
                WHERE a.id = UUID_TO_BIN(:id) AND a.status IN ('FINALIZED', 'CANCELLED')
                """, parameter, this::summary).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var answers = jdbc.query("""
                SELECT BIN_TO_UUID(p.question_version_id), p.position_no, p.option_order,
                    IF(a.language = 'FR', v.prompt_fr, v.prompt_ar),
                    IF(a.language = 'FR', v.option_a_fr, v.option_a_ar),
                    IF(a.language = 'FR', v.option_b_fr, v.option_b_ar),
                    IF(a.language = 'FR', v.option_c_fr, v.option_c_ar),
                    IF(a.language = 'FR', v.option_d_fr, v.option_d_ar),
                    answer.selected_option_code, v.correct_code, answer.saved_at
                FROM attempt_questions p JOIN exam_attempts a ON a.id = p.attempt_id
                JOIN question_versions v ON v.id = p.question_version_id
                LEFT JOIN attempt_answers answer ON answer.attempt_id = p.attempt_id
                    AND answer.question_version_id = p.question_version_id
                WHERE p.attempt_id = UUID_TO_BIN(:id) ORDER BY p.position_no
                """, parameter, (row, index) -> {
            String order = row.getString(3);
            List<String> texts = List.of(row.getString(5), row.getString(6), row.getString(7), row.getString(8));
            String selected = row.getString(9);
            String correct = row.getString(10);
            return new Answer(row.getString(1), row.getInt(2), row.getString(4),
                    choice(selected, order, texts), choice(correct, order, texts),
                    "FINALIZED".equals(result.status()) ? correct.equals(selected) : null,
                    utc(row.getObject(11, LocalDateTime.class)), order.chars().mapToObj(c -> choice(String.valueOf((char)c),order,texts)).toList());
        });
        var timing=jdbc.query("""
            SELECT v.duration_minutes,TIMESTAMPDIFF(SECOND,a.opened_at,COALESCE(a.finalized_at,a.cancelled_at))
            FROM exam_attempts a JOIN exam_sessions s ON s.id=a.session_id
            JOIN exam_template_versions v ON v.id=s.template_version_id WHERE a.id=UUID_TO_BIN(:id)
            """,parameter,(row,index)->new Timing(row.getInt(1),Math.max(0,row.getLong(2)))).getFirst();
        return new Detail(result, answers,timing.durationMinutes(),timing.elapsedSeconds());
    }

    private Summary summary(ResultSet row, int index) throws SQLException {
        String status = row.getString("status");
        BigDecimal score = null;
        String decision = null;
        if ("FINALIZED".equals(status)) {
            score = BigDecimal.valueOf(row.getInt("correct_count")).movePointRight(2)
                    .divide(BigDecimal.valueOf(row.getInt("question_count")), 2, RoundingMode.HALF_UP);
            decision = row.getBoolean("passed") ? "ADMITTED" : "FAILED";
        }
        return new Summary(row.getString("attempt_id"), row.getString("session_id"), row.getString("candidate_id"),
                row.getString("first_name"), row.getString("last_name"), row.getString("level"),
                row.getString("language"), status, score, decision,
                utc(row.getObject("finalized_at", LocalDateTime.class)), utc(row.getObject("cancelled_at", LocalDateTime.class)),
                row.getObject("birth_date", java.time.LocalDate.class), row.getString("birth_place"), row.getString("nni"), row.getString("gender"));
    }

    private static Choice choice(String canonical, String order, List<String> texts) {
        return canonical == null ? null : new Choice(
                String.valueOf((char) ('A' + order.indexOf(canonical))), texts.get(canonical.charAt(0) - 'A'));
    }

    private static Instant utc(LocalDateTime timestamp) {
        return timestamp == null ? null : timestamp.toInstant(ZoneOffset.UTC);
    }

    enum AttemptStatus { FINALIZED, CANCELLED }

    record Summary(String attemptId, String sessionId, String candidateId, String firstName, String lastName,
                   String level, String language, String status, BigDecimal scorePercent, String decision,
                   Instant finalizedAt, Instant cancelledAt, java.time.LocalDate birthDate, String birthPlace, String nni, String gender) {}
    record Detail(Summary result, List<Answer> answers,int durationMinutes,long elapsedSeconds) {}
    private record Timing(int durationMinutes,long elapsedSeconds) {}
    record Answer(String questionVersionId, int position, String prompt, Choice selected, Choice correct,
                  Boolean selectionCorrect, Instant savedAt,List<Choice> options) {}
    record Choice(String code, String text) {}
}
