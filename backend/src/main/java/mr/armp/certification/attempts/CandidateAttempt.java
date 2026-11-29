package mr.armp.certification.attempts;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class CandidateAttempt {
    private final JdbcTemplate jdbc;

    CandidateAttempt(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public View current(String candidate, String generation) {
        String id = jdbc.queryForList("""
                SELECT BIN_TO_UUID(a.id) FROM exam_attempts a JOIN exam_sessions s ON s.id = a.session_id
                WHERE a.candidate_id = UUID_TO_BIN(?) AND a.status = 'IN_PROGRESS'
                    AND s.status = 'RUNNING' AND a.expires_at > UTC_TIMESTAMP(6)
                ORDER BY a.opened_at DESC LIMIT 1
                """, String.class, candidate).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND"));
        State state = lockActive(id, candidate, generation);
        List<Question> questions = jdbc.query("""
                SELECT BIN_TO_UUID(p.question_version_id), p.position_no, p.option_order,
                    IF(? = 'FR', v.prompt_fr, v.prompt_ar),
                    IF(? = 'FR', v.option_a_fr, v.option_a_ar),
                    IF(? = 'FR', v.option_b_fr, v.option_b_ar),
                    IF(? = 'FR', v.option_c_fr, v.option_c_ar),
                    IF(? = 'FR', v.option_d_fr, v.option_d_ar),
                    a.selected_option_code, COALESCE(a.revision, 0)
                FROM attempt_questions p JOIN question_versions v ON v.id = p.question_version_id
                LEFT JOIN attempt_answers a ON a.attempt_id = p.attempt_id
                    AND a.question_version_id = p.question_version_id
                WHERE p.attempt_id = UUID_TO_BIN(?)
                ORDER BY p.position_no
                """, (row, index) -> {
            String order = row.getString(3);
            var options = new ArrayList<Option>(4);
            for (int position = 0; position < 4; position++) {
                options.add(new Option(displayCode(position), row.getString(5 + order.charAt(position) - 'A')));
            }
            String selection = row.getString(9);
            return new Question(row.getString(1), row.getInt(2), row.getString(4), options,
                    selection == null ? null : displayCode(order.indexOf(selection)), row.getLong(10));
        }, state.language(), state.language(), state.language(), state.language(), state.language(), id);
        return new View(id, state.language(), state.expiresAt().toInstant(ZoneOffset.UTC), serverTime().toInstant(ZoneOffset.UTC), questions);
    }

    @Transactional
    public Saved save(String id, String questionId, String candidate, String generation,
                      String selectedCode, Long clientRevision) {
        if ((selectedCode != null && !selectedCode.matches("[A-D]"))
                || clientRevision == null || clientRevision < 0 || clientRevision == Long.MAX_VALUE) {
            throw failure(HttpStatus.BAD_REQUEST, "ANSWER_INVALID");
        }
        State state = lockActive(id, candidate, generation);
        String order = jdbc.queryForList("""
                SELECT option_order FROM attempt_questions
                WHERE attempt_id = UUID_TO_BIN(?) AND question_version_id = UUID_TO_BIN(?)
                """, String.class, id, questionId).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "QUESTION_NOT_IN_ATTEMPT"));
        String canonical = selectedCode == null ? null : String.valueOf(order.charAt(selectedCode.charAt(0) - 'A'));
        var prior = jdbc.query("""
                SELECT selected_option_code, revision, saved_at FROM attempt_answers
                WHERE attempt_id = UUID_TO_BIN(?) AND question_version_id = UUID_TO_BIN(?) FOR UPDATE
                """, (row, index) -> new Stored(row.getString(1), row.getLong(2), row.getObject(3, LocalDateTime.class)),
                id, questionId).stream().findFirst().orElse(null);
        long currentRevision = prior == null ? 0 : prior.revision();
        if (prior != null && currentRevision == clientRevision + 1 && Objects.equals(prior.code(), canonical)) {
            return new Saved(prior.savedAt().toInstant(ZoneOffset.UTC), currentRevision);
        }
        if (currentRevision != clientRevision) {
            var conflict = failure(HttpStatus.CONFLICT, "ANSWER_REVISION_CONFLICT");
            conflict.getBody().setProperty("serverRevision", currentRevision);
            throw conflict;
        }

        LocalDateTime savedAt = serverTime();
        if (!savedAt.isBefore(state.expiresAt())) throw failure(HttpStatus.CONFLICT, "ATTEMPT_CLOSED");
        long next = currentRevision + 1;
        if (prior == null) {
            jdbc.update("""
                    INSERT INTO attempt_answers (attempt_id, question_version_id, selected_option_code, revision, saved_at)
                    VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, ?, ?)
                    """, id, questionId, canonical, next, savedAt);
        } else {
            jdbc.update("""
                    UPDATE attempt_answers SET selected_option_code = ?, revision = ?, saved_at = ?
                    WHERE attempt_id = UUID_TO_BIN(?) AND question_version_id = UUID_TO_BIN(?)
                    """, canonical, next, savedAt, id, questionId);
        }
        return new Saved(savedAt.toInstant(ZoneOffset.UTC), next);
    }

    private State lockActive(String id, String candidate, String generation) {
        String sessionId = jdbc.queryForList("""
                SELECT BIN_TO_UUID(session_id) FROM exam_attempts
                WHERE id = UUID_TO_BIN(?) AND candidate_id = UUID_TO_BIN(?)
                """, String.class, id, candidate).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND"));
        State state = jdbc.query("""
                SELECT status, expires_at FROM exam_sessions WHERE id = UUID_TO_BIN(?) FOR UPDATE
                """, (row, index) -> new State(row.getString(1), row.getObject(2, LocalDateTime.class), null),
                sessionId).getFirst();
        if (generation == null || jdbc.queryForList("""
                SELECT id FROM users WHERE id = UUID_TO_BIN(?) AND status = 'ACTIVE'
                    AND candidate_login_generation = ? FOR UPDATE
                """, candidate, generation).isEmpty()) {
            throw failure(HttpStatus.UNAUTHORIZED, "SESSION_REPLACED");
        }
        var attempt = jdbc.query("""
                SELECT status, language, expires_at FROM exam_attempts WHERE id = UUID_TO_BIN(?) FOR UPDATE
                """, (row, index) -> new AttemptState(row.getString(1), row.getString(2), row.getObject(3, LocalDateTime.class)), id).getFirst();
        if (!state.status().equals("RUNNING") || !attempt.status().equals("IN_PROGRESS")
                || attempt.expiresAt() == null || !serverTime().isBefore(attempt.expiresAt())) {
            throw failure(HttpStatus.CONFLICT, "ATTEMPT_CLOSED");
        }
        if(jdbc.queryForObject("SELECT COUNT(*) FROM exam_attempts WHERE id=UUID_TO_BIN(?) AND last_seen_at<TIMESTAMPADD(SECOND,-30,UTC_TIMESTAMP(6))",Integer.class,id)>0)throw failure(HttpStatus.CONFLICT,"NETWORK_INTERRUPTED");
        return new State(state.status(), attempt.expiresAt(), attempt.language());
    }

    private static LocalDateTime serverTime() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }

    private static String displayCode(int position) {
        return String.valueOf((char) ('A' + position));
    }

    private static ResponseStatusException failure(HttpStatus status, String code) {
        var failure = new ResponseStatusException(status, code);
        failure.getBody().setProperty("code", code);
        return failure;
    }

    record View(String id, String language, Instant expiresAt, Instant serverNow, List<Question> questions) {}
    record Question(String id, int position, String prompt, List<Option> options, String selectedCode, long serverRevision) {}
    record Option(String code, String text) {}
    record Saved(Instant savedAt, long serverRevision) {}
    private record State(String status, LocalDateTime expiresAt, String language) {}
    private record AttemptState(String status, String language, LocalDateTime expiresAt) {}
    private record Stored(String code, long revision, LocalDateTime savedAt) {}
}
